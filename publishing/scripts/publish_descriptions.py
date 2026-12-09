
import json
import os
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


# Weblate language code -> Google Play language code.
# Codes not listed here can be used directly if supported by Google Play.
LANGUAGE_MAPPING = {
    "en": "en-US",
    "az": "az-AZ",
    "hy": "hy-AM",
    "eu": "eu-ES",
    "bn": "bn-BD",
    "my": "my-MM",
    "hu": "hu-HU",
    "da": "da-DK",
    "is": "is-IS",
    "es": "es-ES",
    "it": "it-IT",
    "kn": "kn-IN",
    "ky": "ky-KG",
    "km": "km-KH",
    "lo": "lo-LA",
    "mk": "mk-MK",
    "ml": "ml-IN",
    "mr": "mr-IN",
    "mn": "mn-MN",
    "ne": "ne-NP",
    "nl": "nl-NL",
    "no": "no-NO",
    "pl": "pl-PL",
    "ru": "ru-RU",
    "si": "si-LK",
    "ta": "ta-IN",
    "te": "te-IN",
    "tr": "tr-TR",
    "hi": "hi-IN",
    "cs": "cs-CZ",
    "sv": "sv-SE",
    "ja": "ja-JP",
    "fr": "fr-FR",
    "de": "de-DE",
    "he": "iw-IL",
}


# Supported Google Play language codes from your list.
GOOGLE_PLAY_LANGUAGES = {
    "en-US", "az-AZ", "sq", "am", "en-AU", "en-GB",
    "en-CA", "en-IN", "en-SG", "en-ZA", "ar", "hy-AM",
    "af", "eu-ES", "be", "bn-BD", "my-MM", "bg",
    "hu-HU", "vi", "gl-ES", "el-GR", "ka-GE", "gu",
    "da-DK", "zu", "iw-IL", "id", "is-IS", "es-ES",
    "es-419", "es-US", "it-IT", "kk", "kn-IN", "ca",
    "ky-KG", "zh-HK", "zh-TW", "zh-CN", "ko-KR",
    "km-KH", "lo-LA", "lv", "lt", "mk-MK", "ms-MY",
    "ms", "ml-IN", "mr-IN", "mn-MN", "ne-NP",
    "nl-NL", "no-NO", "pa", "fa", "fa-AE", "fa-AF",
    "fa-IR", "pl-PL", "pt-BR", "pt-PT", "rm", "ro",
    "ru-RU", "sr", "si-LK", "sk", "sl", "sw", "th",
    "ta-IN", "te-IN", "tr-TR", "uk", "ur", "fil",
    "fi-FI", "fr-CA", "fr-FR", "hi-IN", "hr", "cs-CZ",
    "sv-SE", "et", "ja-JP",
}


def get_google_play_language(language):
    language = LANGUAGE_MAPPING.get(language, language)

    if language not in GOOGLE_PLAY_LANGUAGES:
        raise ValueError(
            f"Unsupported Google Play language: {language}"
        )

    return language


def load_descriptions():
    descriptions = {}

    files = sorted(DESCRIPTIONS_DIR.glob("full_description*.txt"))

    if not files:
        raise RuntimeError(
            f"No description files found in {DESCRIPTIONS_DIR}"
        )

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

        google_language = get_google_play_language(language)

        if google_language in descriptions:
            raise ValueError(
                f"Duplicate Google Play language: {google_language}"
            )

        description = file.read_text(encoding="utf-8").strip()

        if not description:
            raise ValueError(f"Description is empty: {file.name}")

        if len(description) > MAX_DESCRIPTION_LENGTH:
            raise ValueError(
                f"{file.name}: {len(description)} characters. "
                f"Maximum allowed: {MAX_DESCRIPTION_LENGTH}"
            )

        descriptions[google_language] = description

    return descriptions


def create_service():
    credentials_json = json.loads(
        os.environ["PLAY_SERVICE_ACCOUNT_KEY"]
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

        # Get existing localized listings.
        listings = service.edits().listings().list(
            packageName=PACKAGE_NAME,
            editId=edit_id
        ).execute()

        existing_languages = {
            listing["language"]
            for listing in listings.get("listings", [])
        }

        # Update existing listings or create new ones.
        for language, description in descriptions.items():
            body = {
                "language": language,
                "fullDescription": description
            }

            if language in existing_languages:
                service.edits().listings().patch(
                    packageName=PACKAGE_NAME,
                    editId=edit_id,
                    language=language,
                    body=body
                ).execute()

                print(f"Updated description: {language}")

            else:
                service.edits().listings().insert(
                    packageName=PACKAGE_NAME,
                    editId=edit_id,
                    body=body
                ).execute()

                print(f"Created description: {language}")

        # Validate all changes.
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
                print(
                    f"Warning: could not discard edit: "
                    f"{cleanup_error}"
                )

        raise


def main():
    print(f"Package: {PACKAGE_NAME}")
    print(f"Descriptions directory: {DESCRIPTIONS_DIR}")

    descriptions = load_descriptions()

    print(f"\nFound {len(descriptions)} descriptions:")

    for language, description in descriptions.items():
        print(
            f"  {language}: {len(description)} characters"
        )

    print("\nConnecting to Google Play Developer API...")

    service = create_service()

    publish_descriptions(service, descriptions)


if __name__ == "__main__":
    try:
        main()

    except HttpError as error:
        print(
            f"Google Play API error: {error}",
            file=sys.stderr
        )
        sys.exit(1)

    except Exception as error:
        print(f"Error: {error}", file=sys.stderr)
        sys.exit(1)
