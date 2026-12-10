import argparse
import json
import os
import re
import sys
from pathlib import Path


PACKAGE_NAME = "com.dertefter.wearfiles"
SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]

SCRIPT_DIR = Path(__file__).resolve().parent
PROJECT_DIR = SCRIPT_DIR.parents[1]
FULL_DESCRIPTIONS_DIR = PROJECT_DIR / "publishing" / "full_description"
SHORT_DESCRIPTIONS_DIR = PROJECT_DIR / "publishing" / "short_description"

MAX_FULL_DESCRIPTION_LENGTH = 4000
MAX_SHORT_DESCRIPTION_LENGTH = 80

LANGUAGE_MAPPING = {
    "en": "en-US",
    "az": "az-AZ",
    "hy": "hy-AM",
    "eu": "eu-ES",
    "bn": "bn-BD",
    "my": "my-MM",
    "hu": "hu-HU",
    "gl": "gl-ES",
    "el": "el-GR",
    "ka": "ka-GE",
    "da": "da-DK",
    "is": "is-IS",
    "es": "es-ES",
    "it": "it-IT",
    "kn": "kn-IN",
    "ky": "ky-KG",
    "ko": "ko-KR",
    "km": "km-KH",
    "lo": "lo-LA",
    "mk": "mk-MK",
    "ml": "ml-IN",
    "mr": "mr-IN",
    "mn": "mn-MN",
    "ne": "ne-NP",
    "nl": "nl-NL",
    "no": "no-NO",
    "nb": "no-NO",
    "nb-no": "no-NO",
    "nn": "no-NO",
    "nn-no": "no-NO",
    "pl": "pl-PL",
    "pt": "pt-PT",
    "ru": "ru-RU",
    "si": "si-LK",
    "ta": "ta-IN",
    "te": "te-IN",
    "tr": "tr-TR",
    "fi": "fi-FI",
    "hi": "hi-IN",
    "cs": "cs-CZ",
    "sv": "sv-SE",
    "ja": "ja-JP",
    "fr": "fr-FR",
    "de": "de-DE",
    "he": "iw-IL",
    "he-il": "iw-IL",
    "iw": "iw-IL",
    "in": "id",
    "in-id": "id",
    "tl": "fil",
    "zh-hans": "zh-CN",
    "zh-hans-cn": "zh-CN",
    "zh-hant": "zh-TW",
    "zh-hant-tw": "zh-TW",
    "zh-hant-hk": "zh-HK",
}

KNOWN_GOOGLE_PLAY_LANGUAGES = {
    "af", "am", "ar", "az-AZ", "be", "bg", "bn-BD", "ca", "cs-CZ",
    "da-DK", "de-DE", "el-GR", "en-AU", "en-CA", "en-GB", "en-IN",
    "en-SG", "en-US", "en-ZA", "es-419", "es-ES", "es-US", "et",
    "eu-ES", "fa", "fa-AE", "fa-AF", "fa-IR", "fi-FI", "fil",
    "fr-CA", "fr-FR", "gl-ES", "gu", "hi-IN", "hr", "hu-HU",
    "hy-AM", "id", "is-IS", "it-IT", "iw-IL", "ja-JP", "ka-GE",
    "kk", "km-KH", "kn-IN", "ko-KR", "ky-KG", "lo-LA", "lt", "lv",
    "mk-MK", "ml-IN", "mn-MN", "mr-IN", "ms", "ms-MY", "my-MM",
    "ne-NP", "nl-NL", "no-NO", "pa", "pl-PL", "pt-BR", "pt-PT",
    "rm", "ro", "ru-RU", "si-LK", "sk", "sl", "sq", "sr", "sv-SE",
    "sw", "ta-IN", "te-IN", "th", "tr-TR", "uk", "ur", "vi",
    "zh-CN", "zh-HK", "zh-TW", "zu",
}

_CANONICAL_PLAY_LANGUAGE_BY_LOWER = {
    code.lower(): code for code in KNOWN_GOOGLE_PLAY_LANGUAGES
}


def get_google_play_language(language: str) -> str:
    # Normalize Weblate underscores (e.g. zh_Hans, pt_BR) and Android -r (zh-rCN).
    normalized = language.strip().replace("_", "-")
    normalized = re.sub(r"-r([A-Za-z]{2})$", r"-\1", normalized)
    lowered = normalized.lower()

    mapped = LANGUAGE_MAPPING.get(lowered, normalized)
    return _CANONICAL_PLAY_LANGUAGE_BY_LOWER.get(mapped.lower(), mapped)


def load_descriptions_from_dir(directory: Path, prefix: str, max_length: int) -> dict[str, str]:
    descriptions: dict[str, str] = {}

    if not directory.exists():
        return descriptions

    files = sorted(directory.glob(f"{prefix}*.txt"))
    pattern = re.compile(rf"{re.escape(prefix)}-([a-zA-Z0-9_-]+)\.txt")

    for file in files:
        if file.name == f"{prefix}.txt":
            language = "en-US"
        else:
            match = pattern.fullmatch(file.name)
            if not match:
                raise ValueError(f"Invalid filename: {file.name}")

            language = match.group(1)

        google_language = get_google_play_language(language)

        if google_language in descriptions:
            raise ValueError(
                f"Duplicate Google Play language in {directory.name}: {google_language} (from {file.name})"
            )

        content = file.read_text(encoding="utf-8").replace("\r\n", "\n").strip()

        if not content:
            raise ValueError(f"File is empty: {file.name}")

        if len(content) > max_length:
            raise ValueError(
                f"{file.name}: {len(content)} characters. "
                f"Maximum allowed for {prefix}: {max_length}"
            )

        descriptions[google_language] = content

    return descriptions


def load_all_listings() -> dict[str, dict[str, str | None]]:
    full_descriptions = load_descriptions_from_dir(
        FULL_DESCRIPTIONS_DIR,
        "full_description",
        MAX_FULL_DESCRIPTION_LENGTH,
    )

    short_descriptions = load_descriptions_from_dir(
        SHORT_DESCRIPTIONS_DIR,
        "short_description",
        MAX_SHORT_DESCRIPTION_LENGTH,
    )

    all_languages = set(full_descriptions.keys()) | set(short_descriptions.keys())

    if not all_languages:
        raise RuntimeError(
            f"No description files found in {FULL_DESCRIPTIONS_DIR} or {SHORT_DESCRIPTIONS_DIR}"
        )

    return {
        lang: {
            "full": full_descriptions.get(lang),
            "short": short_descriptions.get(lang),
        }
        for lang in sorted(all_languages)
    }


def create_service():
    from google.oauth2.service_account import Credentials
    from googleapiclient.discovery import build

    raw_key = os.environ.get("PLAY_SERVICE_ACCOUNT_KEY", "").strip()
    if not raw_key:
        raise RuntimeError(
            "Environment variable PLAY_SERVICE_ACCOUNT_KEY is not set."
        )

    key_path = Path(raw_key)
    if not raw_key.startswith("{") and key_path.is_file():
        credentials_json = json.loads(key_path.read_text(encoding="utf-8"))
    else:
        credentials_json = json.loads(raw_key)

    credentials = Credentials.from_service_account_info(
        credentials_json,
        scopes=SCOPES,
    )

    return build(
        "androidpublisher",
        "v3",
        credentials=credentials,
        cache_discovery=False,
    )


def extract_default_title(existing_listings: dict[str, dict]) -> str:
    if "en-US" in existing_listings and existing_listings["en-US"].get("title"):
        return existing_listings["en-US"]["title"]

    for listing in existing_listings.values():
        if listing.get("title"):
            return listing["title"]

    return "WearFiles"


def delete_edit_quietly(service, edit_id: str) -> None:
    try:
        service.edits().delete(
            packageName=PACKAGE_NAME,
            editId=edit_id,
        ).execute()
        print("Edit discarded.")
    except Exception as cleanup_error:
        print(f"Warning: could not discard edit: {cleanup_error}")


def publish_descriptions(service, listings_data: dict[str, dict[str, str | None]], dry_run: bool = False) -> None:
    edit_id = None

    try:
        edit = service.edits().insert(
            packageName=PACKAGE_NAME,
            body={},
        ).execute()

        edit_id = edit["id"]
        print(f"Created Google Play edit: {edit_id}")

        # Fetch listings currently configured for the app via Google Play API.
        existing_listings_raw = service.edits().listings().list(
            packageName=PACKAGE_NAME,
            editId=edit_id,
        ).execute().get("listings", [])

        existing_listings = {
            listing["language"]: listing
            for listing in existing_listings_raw
        }

        print(f"Existing Google Play listings ({len(existing_listings)}): {', '.join(sorted(existing_listings)) or 'none'}")

        default_title = extract_default_title(existing_listings)
        changes_made = 0

        for language, data in listings_data.items():
            if language in existing_listings:
                existing = existing_listings[language]
                body: dict[str, str] = {"language": language}

                if data["full"] is not None and data["full"] != existing.get("fullDescription"):
                    body["fullDescription"] = data["full"]
                if data["short"] is not None and data["short"] != existing.get("shortDescription"):
                    body["shortDescription"] = data["short"]

                if len(body) == 1:
                    print(f"Unchanged description: {language}")
                    continue

                service.edits().listings().patch(
                    packageName=PACKAGE_NAME,
                    editId=edit_id,
                    language=language,
                    body=body,
                ).execute()

                changes_made += 1
                print(f"Updated description: {language}")
            else:
                if not data["full"] or not data["short"]:
                    print(
                        f"Warning: skipping new listing '{language}' because both "
                        "full and short descriptions are required to create a new Play listing."
                    )
                    continue

                if language not in KNOWN_GOOGLE_PLAY_LANGUAGES:
                    print(
                        f"Note: '{language}' is not in the built-in Play language list; "
                        "attempting creation via Google Play API..."
                    )

                body = {
                    "language": language,
                    "title": default_title,
                    "fullDescription": data["full"],
                    "shortDescription": data["short"],
                }

                try:
                    service.edits().listings().update(
                        packageName=PACKAGE_NAME,
                        editId=edit_id,
                        language=language,
                        body=body,
                    ).execute()
                except Exception as api_error:
                    status = getattr(getattr(api_error, "resp", None), "status", None)
                    if status == 400 and language not in KNOWN_GOOGLE_PLAY_LANGUAGES:
                        print(
                            f"Warning: Google Play API rejected unsupported language "
                            f"'{language}', skipping: {api_error}"
                        )
                        continue
                    raise

                changes_made += 1
                print(f"Created description: {language}")

        if changes_made == 0:
            print("No description changes detected; skipping commit.")
            delete_edit_quietly(service, edit_id)
            edit_id = None
            return

        service.edits().validate(
            packageName=PACKAGE_NAME,
            editId=edit_id,
        ).execute()
        print("Edit validation successful.")

        if dry_run:
            print("Dry-run enabled; discarding validated edit without committing.")
            delete_edit_quietly(service, edit_id)
            edit_id = None
            return

        service.edits().commit(
            packageName=PACKAGE_NAME,
            editId=edit_id,
            changesInReviewBehavior="ERROR_IF_IN_REVIEW",
        ).execute()

        print("Successfully published all descriptions!")

    except Exception:
        if edit_id:
            delete_edit_quietly(service, edit_id)
        raise


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Publish localized Google Play store descriptions."
    )
    parser.add_argument(
        "--check-files",
        action="store_true",
        help="Validate local description files without connecting to Google Play API.",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Upload and validate changes via Google Play API without committing.",
    )
    return parser.parse_args()


def main() -> None:
    args = parse_args()

    print(f"Package: {PACKAGE_NAME}")
    print(f"Full descriptions directory: {FULL_DESCRIPTIONS_DIR}")
    print(f"Short descriptions directory: {SHORT_DESCRIPTIONS_DIR}")

    listings_data = load_all_listings()

    print(f"\nFound {len(listings_data)} languages to process:")
    for language, data in listings_data.items():
        details = []
        if data["full"]:
            details.append(f"full: {len(data['full'])} chars")
        if data["short"]:
            details.append(f"short: {len(data['short'])} chars")
        print(f"  {language}: {', '.join(details)}")

    if args.check_files:
        print("\nLocal description files check passed.")
        return

    print("\nConnecting to Google Play Developer API...")
    service = create_service()
    publish_descriptions(service, listings_data, dry_run=args.dry_run)


if __name__ == "__main__":
    try:
        main()
    except Exception as error:
        if getattr(error, "resp", None) is not None:
            print(f"Google Play API error: {error}", file=sys.stderr)
        else:
            print(f"Error: {error}", file=sys.stderr)
        sys.exit(1)
