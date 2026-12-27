# ARCANA — Arquitectura Multiplataforma / PWA y Despliegue Web

- **Versión:** `2.3.0` | **Última actualización:** `2026-12-26`
- **Estado actual:** **Plan técnico documentado — NO desplegado en Web ni en `arcana.web.app`.**

## 1. Diagnóstico Honesto del Entorno Actual

- Este entorno de compilación genera **únicamente aplicaciones nativas Android (`Kotlin + Jetpack Compose + Gradle`)**.
- No dispone de runtime Node.js/Vite/Wasm ni credenciales de despliegue a Firebase Hosting (`firebase deploy`), por lo que **no existe hoy una versión web/PWA desplegada ni compatible en navegadores**.
- No se modificó ni rompió el proyecto Android nativo ni se simuló un despliegue web falso.

## 2. Qué Partes del Proyecto Son Específicas de Android

| Componente actual | Dependencia Android | Equivalente requerido para Web/PWA |
|---|---|---|
| Interfaz (`ui/`) | Jetpack Compose Android (`androidx.*`, `DisplayManager`, `BackHandler`) | React/TypeScript + Tailwind **o** Compose Multiplatform Web/Wasm |
| Audio (`ArcanaAudio.kt`, `ArcanaSkillAudio.kt`) | `SoundPool` / `MediaPlayer` / `AudioTrack` | Web Audio API + archivos `.ogg`/`.mp3` cacheados |
| Almacenamiento local (`ArcanaDatabase.kt`, `GameSettingsRepository.kt`) | `SharedPreferences` / Room | `IndexedDB` + `localStorage` |
| Autenticación Online (`OnlineAuthHelper.kt`) | `CredentialManager` (`GetSignInWithGoogleOption`) | Firebase Auth Web (`GoogleAuthProvider` + `signInWithPopup`/`signInWithRedirect`) |
| Sincronización Online (`FirestoreOnlineRepository.kt`) | Firebase Android SDK | Firebase Web Modular SDK (`firebase/firestore`) compartiendo el **mismo proyecto y reglas** |
| Vibración / hápticos | `Vibrator` / `HapticFeedback` | `navigator.vibrate(...)` con fallback silencioso |

## 3. Qué Partes Son Reutilizables Directamente

- Reglas oficiales de mazo, cartas, turnos y ganador (`ArcanaGameEngine.kt`, `DeckFactory.kt`).
- Catálogo y guías de las 23 habilidades oficiales y 9 espacios reservados (`SkillLibrary.kt`, `SkillPlainGuide`).
- Lógica de selección de 16 habilidades sin duplicados (`SkillSelectorEngine.kt`).
- Lógica de **Solo Herramienta** (`ToolMatchEngine.kt`) y `Bajo Cero = 4 turnos propios`.
- Proyecto Firebase actual (`gen-lang-client-0019086725`) y sus reglas de seguridad en `firestore.rules`.

## 4. Dos Opciones Reales de Migración (Recomendadas)

### Opción A — PWA dedicada (React + TypeScript + Vite) [Más rápida y ligera]
- Mejor soporte para iPhone/iPad Safari, Android Chrome y navegadores de escritorio.
- Bundle muy pequeño, carga instantánea y Service Worker (`vite-plugin-pwa`) para soporte offline en **En Casa** y **Solo Herramienta**.
- Comparte **exactamente** el esquema de Firestore y cuentas Google con la app Android para partidas cross-play.

### Opción B — Compose Multiplatform (`commonMain` + `wasmJsMain`)
- Permite compartir `ArcanaGameEngine`, `SkillLibrary`, `SkillSelectorEngine`, `ToolMatchEngine` y `ArcanaModels` sin reescribir reglas.
- Requiere migrar APIs JVM/Android (p. ej. `java.util.UUID`, `AudioTrack`, `SharedPreferences`) a `expect/actual`.
- Mayor tamaño de descarga inicial en Safari móvil; recomendable validar compatibilidad WebAssembly antes de producción.

## 5. Plan Gratuito de Firebase Spark (Hosting + Auth + Firestore)

Para alojar ARCANA Web como PWA en el plan gratuito **Spark**:
1. Crear la Web App dentro del proyecto Firebase existente (o un proyecto dedicado `arcana-web`).
2. Configurar `firebase.json` para hosting estático (`public: "dist"`), rewrite SPA a `/index.html` y encabezados de caché apropiados para `manifest.webmanifest` y `sw.js`.
3. Añadir `manifest.webmanifest` con iconos (`192x192`, `512x512`, `maskable`), `display: "standalone"`, `theme_color` y `background_color` coherentes con ARCANA.
4. Registrar el dominio autorizado en Firebase Auth (Google Sign-In).
5. Reutilizar las mismas reglas `firestore.rules` (lectura/escritura autenticada y autoridad del host).
6. Respetar límites de Spark (evitar listeners innecesarios, consolidar escrituras de estado por turno y limpiar salas antiguas).

## 6. Lista de Verificación Pre-Lanzamiento Web (Pendiente)

- [ ] Repositorio o módulo Web/PWA real inicializado y compilado (`npm run build` o `./gradlew wasmJsBrowserDistribution`).
- [ ] `Solo Herramienta`, `En Casa` y `Online` funcionales con audio Web Audio API.
- [ ] Pruebas automatizadas de paridad entre reglas Android y Web (`Bajo Cero = 4 turnos propios`, `El Más Amado = N*3`, `Juicio Final`, `16` habilidades únicas).
- [ ] Verificación real en Chrome Android, Safari iOS y navegador de escritorio.
- [ ] Despliegue con `firebase deploy --only hosting,firestore:rules`.
