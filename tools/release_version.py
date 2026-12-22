"""Calculate the visible version and APK label from stable GitHub Releases."""

import json
import re
import sys

NUMBER = r"(?:0|[1-9][0-9]*)"
SERIES = re.compile(rf"{NUMBER}\.{NUMBER}")
TAG = re.compile(rf"v{NUMBER}\.{NUMBER}\.{NUMBER}")
APK = "RegistroBebe.apk"
LABEL = f"{APK} · compilación "
LEGACY = (0, 1)
MAX_INT = 2_147_483_647


def previous_build(release, version):
    files = [asset for asset in release["assets"] if asset["name"] == APK]
    if len(files) != 1:
        raise ValueError("Se esperaba una única APK en la publicación anterior.")
    label = files[0].get("label")
    if version[:2] == LEGACY and not label:
        return version[2]
    match = re.fullmatch(re.escape(LABEL) + r"([1-9][0-9]*)", label or "")
    if not match:
        raise ValueError("No se encontró el código de Android de la publicación anterior.")
    code = int(match[1])
    if version[:2] == LEGACY and code != version[2]:
        raise ValueError("Código incompatible con la serie 0.1.")
    return code


def release_version(series, code, releases):
    if not SERIES.fullmatch(series) or not 1 <= code <= MAX_INT:
        raise ValueError("Serie o código de Android incorrecto.")
    target = tuple(map(int, series.split(".")))
    if target < LEGACY or max(target) > MAX_INT:
        raise ValueError("Serie fuera de rango.")

    # Include stable releases that finished while a newer commit was already on main.
    versions = {}
    for release in releases:
        if release["draft"] or release["prerelease"]:
            continue
        tag = release["tag_name"]
        if not TAG.fullmatch(tag):
            raise ValueError(f"Etiqueta estable inesperada: {tag!r}")
        versions[tuple(map(int, tag[1:].split(".")))] = release

    patch = 0
    if versions:
        previous = max(versions)
        last_code = previous_build(versions[previous], previous)
        if target < previous[:2] or code < last_code:
            raise ValueError("La nueva versión debe avanzar respecto de la publicada.")
        if code == last_code:
            if target != previous[:2]:
                raise ValueError("El código ya pertenece a otra serie.")
            return f"{series}.{previous[2]}"  # Idempotent workflow retry.
        if target == previous[:2]:
            patch = previous[2] + 1

    # Clients through 0.1.19 expect the patch number to be the Android versionCode.
    if target == LEGACY:
        patch = code
    if patch > MAX_INT:
        raise ValueError("Cambiá de serie antes de publicar.")
    return f"{series}.{patch}"


if __name__ == "__main__":
    # gh api --paginate --slurp returns one array per page.
    pages = json.load(sys.stdin)
    run = int(sys.argv[2])
    version = release_version(sys.argv[1], run, (row for page in pages for row in page))
    print(f"VERSION={version}")
    print(f"APK_LABEL={LABEL}{run}")
