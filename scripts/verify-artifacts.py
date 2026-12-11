"""Verify the two independent deliverables and embedded JavaFX modules."""
import io
from zipfile import ZipFile

with ZipFile("src/backend/target/regor-backend.jar") as jar:
    names = set(jar.namelist())
    manifest = jar.read("META-INF/MANIFEST.MF").decode()
    assert "Start-Class: app.regor.backend.RegorBackendApplication" in manifest
    assert not any("app/regor/desktop/" in n or "javafx-" in n for n in names)
    assert any(n.startswith("BOOT-INF/lib/") for n in names)
with ZipFile("src/desktop/target/Regor.jar") as jar:
    names = set(jar.namelist())
    assert "Main-Class: app.regor.desktop.DesktopBootstrap" in jar.read("META-INF/MANIFEST.MF").decode()
    assert "app/regor/desktop/Launcher.class" in names
    assert not any("app/regor/backend/" in n or n.startswith("BOOT-INF/") or "backend.jar" in n for n in names)
    assert not any(n.startswith("javafx/") for n in names)
    for platform in ("win", "mac", "mac-aarch64", "linux"):
        for module in ("base", "graphics", "controls"):
            path = f"META-INF/regor/javafx/{platform}/javafx-{module}.jar"
            with ZipFile(io.BytesIO(jar.read(path))) as native:
                assert "module-info.class" in native.namelist(), path
                if module == "graphics":
                    suffix = {"win": ".dll", "mac": ".dylib", "mac-aarch64": ".dylib", "linux": ".so"}[platform]
                    assert any(n.endswith(suffix) for n in native.namelist()), path
print("Backend and desktop artifacts verified.")
