# Guía Genio · Neuquén, Alto Valle y Vaca Muerta

**Guía Genio** es la aplicación móvil nativa en Kotlin y Jetpack Compose diseñada para conectar comercios, proveedores industriales, servicios petroleros y consumidores en toda la región de Neuquén, el Alto Valle de Río Negro y Vaca Muerta.

---

## Características Principales

1. **Directorio Comercial Regional (14 Ciudades):**
   - Cobertura completa para Neuquén Capital, Cipolletti, Plottier, Centenario, Añelo, Rincón de los Sauces, General Roca, Allen, Cinco Saltos, Cutral Co, Plaza Huincul, Villa Regina, Zapala y San Martín de los Andes.
   - Sincronización multi-ciudad integrada mediante **Google Places API (New)** y **OpenStreetMap** persistida en base de datos local **Room**.

2. **Mapa Interactivo con Osmdroid:**
   - Visualización de pines geolocalizados con colores institucionales por rubro.
   - Centrado rápido en la ubicación GPS actual mediante `FusedLocationProviderClient`.
   - Caché de mosaicos offline para operación en zonas remotas de Vaca Muerta.

3. **Selector Dinámico de Categorías y Búsqueda Predictiva:**
   - Filtrado instantáneo por rubros (Restaurantes, Talleres, Servicios Industriales, Salud, Ferreterías, etc.).
   - Búsqueda insensible a mayúsculas y tildes sobre nombres, direcciones y rubros.

4. **Portal para Dueños de Comercios y Suscripción Cloud (Firestore):**
   - Autenticación segura mediante Google Sign-In con `CredentialManager`.
   - Publicación y edición de fichas comerciales, horarios, estado operativo (Abierto / Cerrado) y delivery.
   - Panel de métricas y estadísticas semanales de visitas e interacciones.

5. **Utilidades Especiales ("Guía Genio · Códigos y Colores"):**
   - Buscador predictivo en tiempo real de códigos de color e industrial (RAL, HEX).
   - Sistema de favoritos locales con persistencia en Room.

---

## Arquitectura y Tecnologías

- **Lenguaje:** Kotlin 100%
- **UI:** Jetpack Compose & Material Design 3 (con soporte para modo claro y oscuro).
- **Arquitectura:** MVVM (Model-View-ViewModel) con Kotlin Coroutines y Flows reactivos.
- **Base de Datos Local:** Room Database con migraciones automatizadas.
- **Backend y Autenticación:** Firebase Firestore y Firebase Auth (Google Sign-In).
- **Mapas:** Osmdroid (CartoVoyager / Mapnik tiles con soporte offline).

---

## Configuración y Compilación

1. Clona el repositorio en Android Studio (Giraffe o superior).
2. Configura tu clave de API en el archivo `.env` o en el panel **Secrets** de AI Studio bajo la variable `GOOGLE_MAPS_API_KEY`.
3. Sincroniza el proyecto con Gradle (`gradle assembleDebug`) y ejecútalo en tu dispositivo o emulador Android.
