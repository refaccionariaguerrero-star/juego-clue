# Guía rápida para activar Multijugador Online (Firebase)

Todo el código de salas con clave, lobby en tiempo real, temporizador por turno y reconexión automática ya está integrado en la app. Solo falta conectar tu proyecto gratuito de Firebase:

1. Entra a [Firebase Console](https://console.firebase.google.com/) y crea un proyecto nuevo llamado **Juego Clue** (plan gratuito **Spark**).
2. En el menú del proyecto, pulsa **Agregar app → Android** y registra el paquete exacto:
   - `com.juegoclue.app`
3. Descarga el archivo **`google-services.json`** y colócalo en:
   - `C:\Users\Hogar\Documents\APPS\JUEGO CLUE\app\google-services.json`
   *(Este archivo ya está protegido en `.gitignore` según la Regla 10 para no subirlo a GitHub).*
4. En Firebase Console activa dos servicios gratuitos:
   - **Authentication → Sign-in method → Anónimo (Anonymous)** → Habilitar.
   - **Realtime Database → Crear base de datos** (elige región cercana y reglas de acceso autenticado):
     ```json
     {
       "rules": {
         "rooms": {
           ".read": "auth != null",
           ".write": "auth != null"
         }
       }
     }
     ```
5. Recompila el APK release y ¡listo! El botón **Multijugador Online** creará y sincronizará salas reales entre cualquier celular con internet.

