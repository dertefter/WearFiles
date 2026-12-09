
import json
import re
import sys
from pathlib import Path

from google.oauth2.service_account import Credentials
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError


PACKAGE_NAME = "com.dertefter.wearfiles"
SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]

SCRIPT_DIR = Path(__file__).resolve().parent
PROJECT_DIR = SCRIPT_DIR.parents[1]
DESCRIPTIONS_DIR = PROJECT_DIR / "publishing" / "full_description"

MAX_DESCRIPTION_LENGTH = 4000


def load_descriptions():
    descriptions = {}

    files = sorted(DESCRIPTIONS_DIR.glob("full_description*.txt"))

    if not files:
        raise RuntimeError(f"No description files found in {DESCRIPTIONS_DIR}")

    for file in files:
        if file.name == "full_description.txt":
            language = "en-US"
        else:
            match = re.fullmatch(
                r"full_description-([a-zA-Z0-9-]+)\.txt",
                file.name
            )

            if not match:
                raise ValueError(f"Invalid filename: {file.name}")

            language = match.group(1)

        if language in descriptions:
            raise ValueError(f"Duplicate language: {language}")

        description = file.read_text(encoding="utf-8").strip()

        if not description:
            raise ValueError(f"Description is empty: {file.name}")

        if len(description) > MAX_DESCRIPTION_LENGTH:
            raise ValueError(
                f"{file.name}: {len(description)} characters. "
                f"Maximum allowed: {MAX_DESCRIPTION_LENGTH}"
            )

        descriptions[language] = description

    return descriptions


def create_service():
    credentials_json = json.loads(
        __import__("os").environ["PLAY_SERVICE_ACCOUNT_KEY"]
    )

    credentials = Credentials.from_service_account_info(
        credentials_json,
        scopes=SCOPES
    )

    return build(
        "androidpublisher",
        "v3",
        credentials=credentials,
        cache_discovery=False
    )


def publish_descriptions(service, descriptions):
    edit_id = None

    try:
        # Create a new edit.
        edit = service.edits().insert(
            packageName=PACKAGE_NAME,
            body={}
        ).execute()

        edit_id = edit["id"]

        print(f"Created Google Play edit: {edit_id}")

        # Update only fullDescription, preserving other listing fields.
        for language, description in descriptions.items():
            service.edits().listings().update(
                packageName=PACKAGE_NAME,
                editId=edit_id,
                language=language,
                body={
                    "language": language,
                    "fullDescription": description
                }
            ).execute()

            print(f"Updated description: {language}")

        # Validate all changes before committing.
        service.edits().validate(
            packageName=PACKAGE_NAME,
            editId=edit_id
        ).execute()

        print("Edit validation successful.")

        # Commit all localizations together.
        service.edits().commit(
            packageName=PACKAGE_NAME,
            editId=edit_id,
            changesInReviewBehavior="ERROR_IF_IN_REVIEW"
        ).execute()

        print("Successfully published all descriptions!")

    except Exception:
        if edit_id:
            try:
                service.edits().delete(
                    packageName=PACKAGE_NAME,
                    editId=edit_id
                ).execute()
                print("Uncommitted edit discarded.")
            except Exception as cleanup_error:
                print(f"Warning: could not discard edit: {cleanup_error}")

        raise


def main():
    print(f"Package: {PACKAGE_NAME}")
    print(f"Descriptions directory: {DESCRIPTIONS_DIR}")

    descriptions = load_descriptions()

    print(f"\nFound {len(descriptions)} descriptions:")

    for language, description in descriptions.items():
        print(f"  {language}: {len(description)} characters")

    print("\nConnecting to Google Play Developer API...")

    service = create_service()

    publish_descriptions(service, descriptions)


if __name__ == "__main__":
    try:
        main()
    except HttpError as error:
        print(f"Google Play API error: {error}", file=sys.stderr)
        sys.exit(1)
    except Exception as error:
        print(f"Error: {error}", file=sys.stderr)
        sys.exit(1)
