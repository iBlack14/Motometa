# MotoMeta

App Android para ahorrar por una moto y otras metas. Registras tus abonos y ves cuánto llevas, cuánto te falta y cómo avanzas cada mes.

## Funciones

- **Metas:** precio objetivo, foto y progreso de cada una.
- **Abonos:** registro, eliminación y opción de deshacer.
- **Progreso:** gráficos por mes y comparación con tu objetivo mensual.
- **Monedas:** soles, dólares y otras, con símbolo configurable.
- **Cuentas de pago:** guarda y comparte tus datos y tu código QR.
- **Detección de pagos:** lee avisos de Efectibank, por notificación o Gmail, y propone el abono.
- **Cuenta:** inicio de sesión con Google y datos en la nube.

## Tecnologías

Kotlin · Jetpack Compose · Material 3 · Firebase Auth · Cloud Firestore · Coroutines y Flow · Coil

## Seguridad de los datos

Las [reglas de Firestore](firestore.rules) deniegan todo por defecto y cada usuario solo accede a lo suyo. Tienen pruebas en `firestore.test.js`.

## Ejecutar el proyecto

1. Clona el repositorio y ábrelo en Android Studio.
2. Crea un proyecto en Firebase con Authentication (Google) y Firestore.
3. Coloca tu `google-services.json` en `app/`.
4. Copia `.env.example` como `.env`.
5. Ejecuta la app en un dispositivo con Android 7.0 o superior.

La lectura de Gmail necesita además tu propio cliente OAuth de Google.

## Pruebas

```bash
./gradlew test
```

Cubren cálculos de progreso, metas, cuentas y capturas de las pantallas principales.

## Autor

Alonso Huancas · [LinkedIn](https://www.linkedin.com/in/alonsoyhc/)
