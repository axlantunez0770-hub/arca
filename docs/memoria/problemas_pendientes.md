# ARCANA — Problemas Conocidos y Pendientes

- **Versión:** `2.3.0` | **Última actualización:** `2026-12-26`

## 1. Pendientes de Verificación Manual en Emulador / Dispositivo Real
- **Ruleta Rusa (audio y ritmo):** Escuchar en dispositivo físico el balance entre `playRouletteCylinderLoad`, `playRouletteChamberSpin`, `playRouletteSuspenseBeat`, `playRouletteDryRelief` y `R.raw.sfx_roulette_bang`.
- **Descongelación de Bajo Cero (audio y animación):** Confirmar en dispositivo físico el sonido cristalino `playBajoCeroThaw` y las grietas/esquirlas de `BajoCeroThawBurstOverlay` tanto en el HUD inferior propio como en asientos rivales.
- **Reanudación tras varios minutos en segundo plano:** Probar manualmente en Android real salir durante turno de bot, minimizar la app varios minutos y volver (en JVM/unit tests se verifica la lógica de `BotTurnLifecycleController`, pero no el proceso de Android kill/recreation del SO).
- **Online Ruleta Rusa sincronizada:** Comprobar con dos cuentas reales que el disparo iniciado por el host sincronice visualmente la animación de resultado en todos los clientes (actualmente el cliente usa estado público de solo lectura sin revelar `bulletChamber`, pero `activeShot` cinematográfico en tiempo real es local al modo `En Casa`; añadir evento `ROULETTE_SHOT` compartido opcional queda pendiente si se desea animación sincronizada segundo a segundo entre dispositivos).
- **Expansión Web/PWA (`arcana.web.app`):** Pendiente de implementación y despliegue externo; este entorno compila únicamente Android nativo (`APK`). Ver plan técnico en `docs/memoria/multiplataforma_pwa.md`.

## 2. Limitaciones Técnicas Conocidas
- Advertencias menores del compilador Kotlin sobre `Icons.Rounded.MenuBook` / `Login` / `Undo` (migrar a `AutoMirrored` en futura limpieza cosmética) y `TabRow` deprecado en `SoloToolScreen.kt`.
- Los espacios de habilidades 24–32 permanecen vacíos a propósito (`isReserved = true`) hasta decisión oficial.

## 3. Reglas de Higiene
- No marcar ninguno de los pendientes manuales anteriores ni la versión Web/PWA como resuelto o desplegado hasta probarlo realmente.
