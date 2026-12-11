import os
import shutil
import subprocess
import sys
from pathlib import Path


def run_maven(pom_path: str, error_message: str) -> None:
    mvn = shutil.which("mvn") or "mvn"
    result = subprocess.run([mvn, "-B", "-f", pom_path, "clean", "verify"])
    if result.returncode != 0:
        sys.exit(error_message)


def main() -> None:
    script_dir = Path(__file__).resolve().parent
    os.chdir(script_dir)

    run_maven("src/backend/pom.xml", "Backend: build falhou.")
    run_maven("src/desktop/pom.xml", "Desktop: build falhou.")

    dist_dir = Path("dist")
    dist_dir.mkdir(parents=True, exist_ok=True)

    shutil.copy2("src/backend/target/regor-backend.jar", dist_dir / "regor-backend.jar")
    shutil.copy2("src/desktop/target/Regor.jar", dist_dir / "Regor.jar")


if __name__ == "__main__":
    main()
