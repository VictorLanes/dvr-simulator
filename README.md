# Simulador DVR/NVR (Android)

Simulador de DVR/NVR em **Kotlin + Jetpack Compose (Material 3, dark)**, arquitetura **MVVM**,
persistência com **Room**, configurações com **DataStore** e player **LibVLC** (RTSP real + MP4 em loop).

## Telas
- **Ao Vivo** — mosaico 1x1 / 2x2 / 3x3, overlay com nome, relógio em tempo real, `REC` piscando /
  `OFFLINE`, áudio e snapshot; duplo toque expande um canal para tela cheia (main-stream).
- **Câmeras** — cadastrar / editar / remover canais (nome, fonte RTSP ou MP4, URL, gravação);
  botão **Carregar preset de teste** com 4 streams públicos.
- **Armazenamento** — leitura real via `StatFs` (gauge de uso), **HD virtual** (500 GB / 1 TB / 2 TB),
  **gravação cíclica** × parar quando cheio, estimativa de dias por bitrate, lista de gravações
  com reprodução e exclusão.

## Build
APK gerado pelo GitHub Actions (`.github/workflows/build.yml`) a cada push na branch `main`.
O APK sai em **Releases** e também como artefato do workflow.

Stack: AGP 8.5.2 · Kotlin 1.9.24 · Compose BOM 2024.06 · Room 2.6.1 (KSP) · libVLC 3.5.1 · minSdk 24 / target 34.
