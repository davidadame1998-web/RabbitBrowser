# Rabbit Browser – navegador Android ligero, sin telemetría, con bloqueo de anuncios

## Compilar la APK
1. Instala Android Studio (Koala o más reciente) y abre esta carpeta (File > Open).
2. Deja que sincronice Gradle (si pide versión, usa Gradle 8.7).
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
   O por terminal: `gradle assembleRelease` -> app/build/outputs/apk/release/app-release.apk
4. Pasa la APK al celular, permite "instalar apps desconocidas" e instálala.
5. Ajustes de Android > Apps > Apps predeterminadas > Navegador: elige "Rabbit Browser".

## Personalizar
- Página principal y colores: botón de tres puntos dentro de la app.
- Lista de bloqueo: app/src/main/assets/blocklist.txt (un dominio por línea).

## Compilar en GitHub (sin Android Studio)
Sube todo el contenido de esta carpeta a un repositorio nuevo. En la pestaña Actions
se ejecuta "Build APK"; al terminar, descarga la APK desde la sección Artifacts.
