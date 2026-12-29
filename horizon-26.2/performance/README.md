# Fabric 26.2 · OpenCL and terrain updates

[Download the four optional modules](https://github.com/X2XMTUCI/Caustica-Horizon/releases/tag/horizon-26.2-opencl-0.1.0) · [Renderer and Vulkan bridges](https://github.com/X2XMTUCI/Caustica-Horizon/releases/tag/horizon-26.2-mfg-1.2.1) · [Base profile](../README.md)

Voxy LOD OpenCL builds the four coarser levels of a normal Voxy section on the GPU. It runs on Voxy’s own ingestion path even with background seed generation disabled. Terrain Climate uses C2ME OpenCL to supply six climate fields to TerraBlender. Horizon Streaming and Horizon SER are separate client options for Caustica. You can install each module independently with its dependencies.

## Установка

Используй Minecraft Java 26.2, Java 25 и Fabric Loader 0.19.5. Закрой игру и сохрани прежние JAR. Скачай нужные модули из релиза и положи по одной версии в `mods`. Установи их зависимости отдельно. Базовый рендерер и мосты доступны в [предыдущем выпуске](https://github.com/X2XMTUCI/Caustica-Horizon/releases/tag/horizon-26.2-mfg-1.2.1).

| Модуль | Что делает | Зависимости и условия |
| --- | --- | --- |
| Voxy LOD OpenCL 0.1.0 | Строит уровни 8³, 4³, 2³ и 1³ из секции 16³. Обрабатывает и обычные чанки, и данные VoxyChunkWriter | Voxy 0.2.19-beta, C2ME и C2ME OpenCL 0.4.2-alpha.0.73 для 26.2. Voxy SeedGen 0.3.1 необязателен. Для вывода через Caustica нужен мост caustica-horizon-voxy 1.10.0 |
| Terrain Climate 0.1.0 | Считает климат на GPU для новых чанков, сохраняя выбор региона и биома TerraBlender на CPU | C2ME и C2ME OpenCL 0.4.2-alpha.0.73 для 26.2, TerraBlender 26.2.0.0.2 и его зависимости |
| Horizon Streaming 0.1.1 | Учитывает расстояние по высоте при выборе недостающих секций для трассировки | Caustica Horizon 3.2.0-alpha.9-local из профиля 26.2 |
| Horizon SER 0.1.0 | Включает подсказку SER, если соответствующий параметр JVM ещё не задан | Та же версия Caustica. Эффект зависит от поддержки видеокартой и драйвером |

В настройках Voxy включи сам мод, приём чанков и отображение. Им соответствуют поля `enabled`, `ingest_enabled` и `enable_rendering` в `config/voxy-config.json`. Для расчёта LOD обычных чанков фоновое заполнение из сида не требуется. Отдельный мод Voxy SeedGen OpenCL для расчёта высот из сида в этот выпуск не входит.

В журнале `logs/latest.log` строка `Voxy LOD | OpenCL ready` показывает выбранный GPU. При перемещении по миру счётчик `coreSections` показывает число обработанных обычных секций, `seedSections` — секций VoxyChunkWriter. Повторные обновления учитываются отдельно. Готовые данные из кэша могут загружаться без новых вычислений.

Для Terrain Climate проверь `Terrain Climate | OpenCL batches=` на новых территориях. Предупреждение C2ME об отключении штатного `enableBiomesAcceleration` с TerraBlender ожидаемо. Принудительно включать эту опцию не нужно. Генерация на удалённом сервере зависит от его установки.

## Verification and limits

Two runs used a GeForce RTX 4060 Laptop GPU with Vulkan and Caustica in an isolated Overworld. Frame generation was disabled. The first run compared every computed Voxy level with the original CPU implementation before insertion. The second used the normal startup check and disabled background SeedGen filling.

| Run | Voxy ingestion | SeedGen writer | Sections checked against CPU | Differences |
| --- | ---: | ---: | ---: | ---: |
| Full validation | 7,127 | 42,515 | 49,642 | 0 |
| Background SeedGen off | 2,654 | 0 | 128 | 0 |

All 29,040,570 resulting 64-bit values matched in the first run. A separate Terrain Climate test compared 1,941,504 six-field climate samples with the CPU result. There were no differences. The tests cover the sampled areas on the tested hardware. They do not measure an FPS increase. Voxy storage, scheduling, parts of mesh generation, structures and lighting still use the CPU. SeedGen can stop placing distant structures when its layout time limit expires.

By default, Voxy checks the first 128 computed sections per source. Unknown block IDs trigger CPU recalculation of the batch. An OpenCL failure or a parity error disables offload for the session. A missing required dependency can prevent Fabric from starting. Remove the affected module before updating a pinned dependency.

| JVM option | Effect |
| --- | --- |
| `-Dvoxy.lod.validate=true` | Compare every GPU result with the original Voxy implementation |
| `-Dvoxy.lod.off=true` | Keep batching and calculate the levels on the CPU |
| `-Dterrain.climate.validate=true` | Compare each GPU climate sample with the CPU result |
| `-Dterrain.climate.off=true` | Disable Terrain Climate hooks |
| `-Dhorizon.streaming.original=true` | Use the original terrain priority |
| `-Dcaustica.rt.serHint=false` | Explicitly disable the SER hint |

For complete removal, close the game and move the relevant add-on JARs out of `mods`. The add-ons do not replace the renderer, delete the Voxy cache or edit the game configuration.

## Build and test

On Windows with PowerShell 7 and JDK 25, use a local Fabric 26.2 profile with the dependencies in the table. The build requires the SeedGen JAR for its optional lifecycle integration. The standalone GPU test requires an OpenCL driver. The renderer is required for the positive guard tests.

Run this command from the repository root.

```powershell
& .\horizon-26.2\performance\build.ps1 -Test
```

The optional `-Mc` and `-Jdk` arguments select the game directory and JDK. [libraries.txt](libraries.txt) lists the relative paths used by the tested profile. Adjust those paths for launchers with a different library layout. The build uses installed dependencies and writes to the local `build` directory. It does not install mods or start Minecraft.

The tests cover the SER and streaming guards, section ordering, GPU parity on synthetic Voxy sections and handling of an invalid ID. Terrain Climate requires an in-game check. Start a test world with the validation option, move to newly generated terrain and look for nonzero `samples` and `validate=true delta=0` in the same line.
