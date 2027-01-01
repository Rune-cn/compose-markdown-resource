"""Exercise both Android build modes in succession and verify the APK resources."""
import argparse
import os
import subprocess
import tempfile
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
GRADLE = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
BUILD = ROOT / "androidApp" / "build"
PREVIEW = ROOT / "androidApp" / "build-preview" / "export" / "markdown-preview-debug.apk"
APK = Path("outputs/apk/debug/androidApp-debug.apk")
FILE = "assets/composeResources/dev.example.markdown.resources/files/local-preview.md"


def check_apk(path, document=None):
    with ZipFile(path) as apk:
        entries = [item for item in apk.namelist() if item.endswith("/local-preview.md")]
        if document is None:
            if entries:
                raise ValueError(f"Preview present in demo APK: {entries}")
        else:
            if entries != [FILE] or apk.read(FILE) != document.read_bytes():
                raise ValueError("Preview APK has a missing, stale or altered document")
        if not any(n.endswith("/files/README.md") for n in apk.namelist()):
            raise ValueError("Packaged sample is missing")
        if apk.testzip() is not None:
            raise ValueError("Invalid ZIP data")
    print("Verified", path.relative_to(ROOT), flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--file", type=Path, help="Local UTF-8 document to preview instead of a temporary example")
    parser.add_argument("--offline", action="store_true", help="Use the Gradle dependency cache")
    args = parser.parse_args()
    command = [str(GRADLE), ":shared:jvmTest", ":androidApp:assembleDebug", "--console=plain"]
    if args.offline:
        command.append("--offline")
    with tempfile.TemporaryDirectory() as folder:
        if args.file:
            document = args.file.resolve(strict=True)
        else:
            document = Path(folder) / "local test.md"
            document.write_text("# Preview\n\n- [x] Preview only\n", encoding="utf-8")
        subprocess.run(command, cwd=ROOT, check=True)
        check_apk(BUILD / APK)
        subprocess.run([*command, f"-PmarkdownFile={document}"], cwd=ROOT, check=True)
        check_apk(PREVIEW, document)
        check_apk(BUILD / APK)
        subprocess.run(command, cwd=ROOT, check=True)
        check_apk(BUILD / APK)
        check_apk(PREVIEW, document)


if __name__ == "__main__":
    main()
