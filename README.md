# Registro Bebé

Diario para Android que funciona sin conexión en un solo celular. Permite registrar pecho, mamadera, extracción y pañal, y consultar la próxima ventana de toma desde el último fin real.

**[Descargar la última APK](https://github.com/MartinG94/app-registro-bebe/releases/latest/download/RegistroBebe.apk)** · [Ver versiones](https://github.com/MartinG94/app-registro-bebe/releases) · [Alcance y dominio](docs/alcance-y-dominio.md)

## Instalar y actualizar

1. En un celular con Android 8.0 o posterior, iniciá sesión en GitHub con una cuenta que tenga acceso a este repositorio privado.
2. Abrí el enlace de descarga y elegí `RegistroBebe.apk`. Si Android lo solicita, autorizá la instalación desde el navegador utilizado.
3. Para actualizar, instalá la nueva APK sobre la anterior. **No desinstales la app ni borres sus datos** si querés conservar el diario.

Los datos se guardan en el dispositivo. Esta versión no tiene cuentas, sincronización ni copia de seguridad. La descarga de una actualización requiere conexión. El diario funciona sin internet.

## Uso

- En **Hoy**, tocá el cuidado que quieras anotar. Podés usar el cronómetro para pecho o ingresar la hora manualmente. Si hubo pecho y mamadera, guardá dos tomas.
- En **Plan**, elegí el tipo de cada toma. Las extracciones de media mañana y madrugada se registran u omiten por separado. Marcar «No se hizo» no agrega un registro al diario.
- En **Diario**, filtrá por cuidado y tocá un registro para editarlo o eliminarlo.
- En **Calendario**, usá las flechas para cambiar de mes. Un punto bajo el número indica que hay registros. Tocá una fecha para ver sus cuidados y **Hoy** para volver al día actual.
- Desde el ícono de perfil en **Hoy** podés cambiar el intervalo, completar el perfil y activar avisos locales. Los horarios son orientativos. Android puede demorar las notificaciones.

### Adjuntar una foto

Al registrar un pañal u otro cuidado, elegí **Sacar foto** o **Galería** y guardá el registro. Podés agregar una foto después, incluso a una toma ya cronometrada. El ícono de imagen identifica los registros con foto. Abrí el registro y tocá la imagen para ampliarla.

Cada registro admite una foto. Podés reemplazarla o elegir **Quitar foto** y guardar los cambios. La app guarda una copia local privada sin los metadatos originales. Reemplazarla, quitarla o borrar el registro elimina esa copia. Si elegiste una imagen de la galería, el original queda intacto.

## Abrir en Android Studio

Abrí la carpeta raíz que contiene `settings.gradle.kts`. Usá el JDK 21, la plataforma Android 37.0 y Build Tools 36.0.0. Sincronizá Gradle y ejecutá el módulo `app`. El proyecto usa Kotlin, Jetpack Compose y SQLite.

Para validar en Windows, con el JDK y el SDK configurados, ejecutá lo siguiente en PowerShell.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

La APK de desarrollo queda en `app/build/outputs/apk/debug/app-debug.apk`. Usa el sufijo `.debug` y un diario independiente para no afectar la instalación de uso diario.

## Publicación

El [flujo de GitHub Actions](.github/workflows/android.yml) ejecuta pruebas, análisis, compilación y firma con cada envío a `main`. Si pasa las verificaciones, publica en GitHub Releases la APK y su SHA-256. El número de ejecución da la versión `0.1.N` y el código de versión `N`. La descarga estable apunta a la última publicación.

La firma usa los secretos del repositorio `REGISTRO_KEYSTORE` (PKCS12 en Base64, alias `registro`) y `REGISTRO_PASSWORD`. El flujo comprueba la huella del certificado antes de publicar. Conservá una copia segura de la clave y su contraseña fuera de Git. Cambiar de firma impide actualizar directamente las instalaciones anteriores.
