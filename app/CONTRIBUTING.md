# Guía Genio · Guía de Contribución y Despliegue

¡Gracias por tu interés en contribuir a **Guía Genio**! Esta guía describe el flujo de trabajo para colaborar en el desarrollo y la preparación de versiones para producción.

---

## 1. Flujo de Trabajo Git y Ramas

- `main`: Rama principal que contiene las versiones estables listas para producción y distribución.
- `feature/*`: Ramas de trabajo para nuevas funcionalidades (ej. `feature/google-places-sync`, `feature/qr-scanner`).
- `bugfix/*`: Correcciones puntuales de errores.

---

## 2. Ejecución de Pruebas

Antes de enviar cualquier cambio, es obligatorio ejecutar la suite completa de pruebas unitarias y Robolectric para asegurar que no existan regresiones:

```bash
gradle :app:testDebugUnitTest
```

---

## 3. Políticas de Cumplimiento (Google Play)

- **Permisos:** Se utiliza el selector de fotos nativo de Android (Photo Picker) sin solicitar permisos amplios de almacenamiento.
- **Metadatos:** El nombre de la aplicación respeta los límites de caracteres y directrices de la plataforma.
- **Claves y Secretos:** Las claves de API nunca se exponen en el código fuente ni en archivos `local.properties`; se gestionan exclusivamente mediante el panel **Secrets** de AI Studio y `BuildConfig`.
