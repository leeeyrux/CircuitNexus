# baselineprofile — Fase 0

Módulo reservado para los Baseline Profiles.

En Fase 0 solo existe la estructura (para que el proyecto compile con todos
sus módulos desde el día uno). El generador con Macrobenchmark
(`BaselineProfileGenerator`) y el perfil `baseline-prof.txt` llegan en
**Fase 7**, que es cuando se generan los perfiles de arranque y de abrir
la mesa. La app ya lleva `profileinstaller` (1.4.1) como dependencia, que es
lo que instala el perfil en el teléfono.
