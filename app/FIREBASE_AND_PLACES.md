# Guía Genio · Guía de Integración con Firebase y API de Google Maps

Este documento detalla la configuración y el flujo de integración con los servicios en la nube de Firebase (Auth, Firestore) y Google Places API (New) en **Guía Genio**.

---

## 1. Configuración de Firebase

La aplicación utiliza Firebase para:
- **Firebase Authentication:** Autenticación de dueños de comercios mediante Google Sign-In (Credential Manager).
- **Cloud Firestore:** Almacenamiento seguro de comercios publicados, reseñas con calificaciones de estrellas y listas de favoritos.

### Reglas de Seguridad de Firestore (`firestore.rules`)
Las reglas enforcean que:
- Los listados comerciales aprobados (`status == 'APPROVED'`) son de lectura pública.
- Las nuevas altas de comercios inician obligatoriamente con `status = PENDING` e `isActive = false`, vinculadas al `userId` del usuario autenticado.
- Las reseñas requieren una calificación de 1 a 5 estrellas y un comentario de hasta 600 caracteres.

---

## 2. Sincronización con Google Places API (New)

Para poblar masivamente las 14 ciudades de la región (Neuquén, Alto Valle y Vaca Muerta):
- Se emplea el servicio `GooglePlacesSyncService` conectado a `https://places.googleapis.com/v1/places:searchText`.
- Las credenciales se obtienen desde `BuildConfig.GOOGLE_MAPS_API_KEY`, configurada de manera segura a través del panel **Secrets** de AI Studio y el archivo `.env`.
- Los resultados se procesan y guardan en la tabla `imported_places` de Room, integrándose de inmediato en los marcadores del mapa y las vistas de lista.
