# Guía Genio · Guía de Pruebas y Validación (Robolectric)

Guía Genio cuenta con una suite completa de pruebas unitarias y de componentes que se ejecutan localmente en la JVM mediante **Robolectric**, sin requerir un emulador físico o dispositivo conectado.

---

## 1. Clases de Pruebas Principales

- **`GooglePlacesSyncRobolectricTest`**: Valida el parsing de respuestas JSON de Google Places, el rechazo de claves comodín/placeholder, las migraciones de Room (versión 5 a 6) y la integración de lugares importados en el ViewModel.
- **`MapSearchAndGpsRobolectricTest`**: Verifica el filtrado de marcadores en el mapa por nombre y rubro (insensible a tildes), así como las interacciones de UI con la barra de búsqueda y el botón de GPS.
- **`DirectoryLogicRobolectricTest`**: Comprueba el almacenamiento local en Room, la expiración de caché de Overpass (TTL de 24 horas) y la conversión de coordenadas y horarios de apertura.
- **`FirestoreModelMappingTest`**: Asegura el correcto mapeo bidireccional entre los modelos de dominio y los documentos de Firestore respetando las restricciones de seguridad.

---

## 2. Ejecución de la Suite de Pruebas

Para ejecutar todas las pruebas y verificar que el código compila correctamente:

```bash
gradle :app:testDebugUnitTest
```
