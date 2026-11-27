# Guía Genio · Arquitectura y Guía de Desarrollo

Este documento detalla la arquitectura interna, los patrones de diseño y la estructura modular implementada en **Guía Genio**.

---

## 1. Estructura del Proyecto

El código fuente se organiza bajo un enfoque limpio (MVVM) en el paquete `com.example`:

- `com.example.data/`: Capa de datos y repositorios
  - `auth/`: Gestión de autenticación con Firebase Auth y Credential Manager.
  - `local/`: Base de datos local **Room** (`GuiaGenioDatabase`, DAOs, Entidades para comercios, favoritos, colores y lugares importados).
  - `places/`: Clientes de red (`PlacesRepository` para Overpass/Photon y `GooglePlacesSyncService` para Google Places API).
  - `remote/`: Repositorios de Firestore y modelos de serialización.
- `com.example.domain/`: Modelos de dominio agnósticos (`DirectoryBusiness`, `BusinessCategory`, `LocalityRegion`, `ColorCodeItem`).
- `com.example.ui/`: Capas de presentación y ViewModels (`DirectoryViewModel`, `MyBusinessesViewModel`, `ColorGuideViewModel`, `AiAssistantViewModel`).
  - `components/`: Componentes reutilizables de Material 3 (tarjetas, hojas inferiores, barras de búsqueda, selectores).
  - `screens/`: Pantallas principales (`ExploreScreen`, `MapScreen`, `CategoriesScreen`, `ColorGuideScreen`, `FavoritesScreen`, `MyBusinessesScreen`, `AiAssistantScreen`).

---

## 2. Estrategia de Persistencia Híbrida

Guía Genio implementa una estrategia de persistencia robusta para garantizar disponibilidad offline en las zonas petroleras y valles patagónicos:
1. **Room Database:** Almacena en caché la caché de búsqueda de Overpass, los comercios importados (`imported_places`), favoritos locales y preferencias de usuario.
2. **Cloud Firestore:** Sincroniza en tiempo real los comercios oficiales publicados por dueños, reseñas con calificaciones de estrellas y listas de favoritos en la nube.

---

## 3. Convenciones de Código y Estilo

- **Jetpack Compose:** Todo el diseño visual utiliza Material 3 con tokens semánticos (`MaterialTheme.colorScheme`).
- **Inyección por Constructor:** Se evita el uso de frameworks pesados de inyección de dependencias mediante factorías explícitas (`ViewModelProvider.Factory`).
- **Pruebas Automatizadas:** Cobertura de tests unitarios y de componentes con **Robolectric** (`DirectoryLogicRobolectricTest`, `GooglePlacesSyncRobolectricTest`, `MapSearchAndGpsRobolectricTest`).
