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
FULL_DESCRIPTIONS_DIR = PROJECT_DIR / "publishing" / "full_description"
SHORT_DESCRIPTIONS_DIR = PROJECT_DIR / "publishing" / "short_description"

MAX_FULL_DESCRIPTION_LENGTH = 4000
MAX_SHORT_DESCRIPTION_LENGTH = 80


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


def load_descriptions_from_dir(directory, prefix, max_length):
    descriptions = {}

    if not directory.exists():
        return descriptions

    files = sorted(directory.glob(f"{prefix}*.txt"))

    for file in files:
        if file.name == f"{prefix}.txt":
            language = "en-US"
        else:
            match = re.fullmatch(
                rf"{prefix}-([a-zA-Z0-9-]+)\.txt",
                file.name
            )

            if not match:
                raise ValueError(f"Invalid filename: {file.name}")

            language = match.group(1)

        google_language = get_google_play_language(language)

        if google_language in descriptions:
            raise ValueError(
                f"Duplicate Google Play language in {directory.name}: {google_language}"
            )

        content = file.read_text(encoding="utf-8").strip()

        if not content:
            raise ValueError(f"File is empty: {file.name}")

        if len(content) > max_length:
            raise ValueError(
                f"{file.name}: {len(content)} characters. "
                f"Maximum allowed for {prefix}: {max_length}"
            )

        descriptions[google_language] = content

    return descriptions


def load_all_listings():
    full_descriptions = load_descriptions_from_dir(
        FULL_DESCRIPTIONS_DIR,
        "full_description",
        MAX_FULL_DESCRIPTION_LENGTH
    )

    short_descriptions = load_descriptions_from_dir(
        SHORT_DESCRIPTIONS_DIR,
        "short_description",
        MAX_SHORT_DESCRIPTION_LENGTH
    )

    all_languages = set(full_descriptions.keys()) | set(short_descriptions.keys())

    if not all_languages:
        raise RuntimeError(
            f"No description files found in {FULL_DESCRIPTIONS_DIR} or {SHORT_DESCRIPTIONS_DIR}"
        )

    listings = {}
    for lang in sorted(all_languages):
        listings[lang] = {
            "full": full_descriptions.get(lang),
            "short": short_descriptions.get(lang)
        }

    return listings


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


def publish_descriptions(service, listings_data):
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
        existing_listings_raw = service.edits().listings().list(
            packageName=PACKAGE_NAME,
            editId=edit_id
        ).execute().get("listings", [])

        existing_listings = {
            listing["language"]: listing
            for listing in existing_listings_raw
        }

        # Find default title from existing listings.
        default_title = "WearFiles"
        if "en-US" in existing_listings and existing_listings["en-US"].get("title"):
            default_title = existing_listings["en-US"]["title"]
        elif existing_listings_raw:
            for listing in existing_listings_raw:
                if listing.get("title"):
                    default_title = listing["title"]
                    break

        # Update existing listings or create new ones.
        for language, data in listings_data.items():
            if language in existing_listings:
                body = {
                    "language": language
                }
                if data["full"]:
                    body["fullDescription"] = data["full"]
                if data["short"]:
                    body["shortDescription"] = data["short"]

                service.edits().listings().patch(
                    packageName=PACKAGE_NAME,
                    editId=edit_id,
                    language=language,
                    body=body
                ).execute()

                print(f"Updated description: {language}")

            else:
                body = {
                    "language": language,
                    "title": default_title,
                    "fullDescription": data["full"] or "",
                    "shortDescription": data["short"] or ""
                }

                service.edits().listings().update(
                    packageName=PACKAGE_NAME,
                    editId=edit_id,
                    language=language,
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
    print(f"Full descriptions directory: {FULL_DESCRIPTIONS_DIR}")
    print(f"Short descriptions directory: {SHORT_DESCRIPTIONS_DIR}")

    listings_data = load_all_listings()

    print(f"\nFound {len(listings_data)} languages to update:")

    for language, data in listings_data.items():
        details = []
        if data["full"]:
            details.append(f"full: {len(data['full'])} chars")
        if data["short"]:
            details.append(f"short: {len(data['short'])} chars")
        print(f"  {language}: {', '.join(details)}")

    print("\nConnecting to Google Play Developer API...")

    service = create_service()

    publish_descriptions(service, listings_data)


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
