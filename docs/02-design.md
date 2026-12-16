# Giro — Design

> **Versão:** 1.0 · **Data:** 13/12/2026 · **Status:** aprovado
> **Base:** [01-requirements.md](01-requirements.md) · **Próximo documento:** [03-todo.md](03-todo.md)

---

## 1. Visão geral

App Android nativo, tudo no celular (D1), em dois módulos Gradle:

| Módulo | O que é | Depende de Android? |
|---|---|---|
| `engine` | Motor de medição: filtros de GPS, análise do rolê, arrancada, selo de confiança, sessões | Não (Kotlin/JVM puro, RNF08) |
| `app` | Telas, banco, serviço de gravação, GPS, sensores, voz, mapa, exportar e backup | Sim |

```
 GNSS (LocationManager) ─┐                       ┌─> Room (bike, ride, sample, drag_*)
 Acelerômetro ───────────┼─> RecordingForegroundService ─> RecordingSessionService ─┤
 Replay CSV (debug) ─────┘        (primeiro plano)          (estado ao vivo)         └─> engine (análise)
                                                                    │
                                              ViewModels <──── StateFlow ────> Telas Compose
```

## 2. Stack

| Peça | Escolha |
|---|---|
| Linguagem | Kotlin 2.4 (D2), Java 17 como alvo de bytecode |
| Build | Gradle 9 + Android Gradle Plugin 9.5 (Kotlin embutido), catálogo de versões |
| UI | Jetpack Compose (BOM 2026.12) + Material 3, só tema claro (atlas rodoviário, fonte Barlow) |
| Navegação | Navigation Compose 2.10 |
| Banco | Room 2.8 (KSP), esquema exportado em `app/schemas` |
| Preferências | DataStore Preferences |
| Mapa | MapLibre Android 13 + estilos do OpenFreeMap (D3), sem chave |
| GPS | `LocationManager` com `GPS_PROVIDER` direto (sem Google Play Services): velocidade Doppler e precisão da velocidade vêm do chip |
| Satélites | `GnssStatus.Callback` (satélites usados no fix) |
| Sensores | `TYPE_LINEAR_ACCELERATION` (~50 Hz) só no modo arrancada |
| Voz | `TextToSpeech` em pt-BR |
| Injeção | Manual (`AppContainer` na `Application`), sem Hilt |
| Testes | JUnit 6 + kotlin-test no `engine`, Kover (≥ 90%), JUnit 4 + ArchUnit no `app` |
| CI | GitHub Actions: testes, lint, cobertura e APK de debug como artefato |

`minSdk` 26 (RNF01), `targetSdk` 36 e `compileSdk` 37.2 (as bibliotecas AndroidX atuais exigem). Gradle 9.9.

## 3. Pastas (camadas)

Mesmo padrão dos outros projetos: pastas de camada na raiz do pacote, assunto só como subpasta dentro da camada. Um teste ArchUnit quebra o build se aparecer pacote fora da lista.

```
engine/src/main/kotlin/br/dev/erick/giro/engine/
  model/       GpsSample, AccelSample, RideStats, DragMetric, DragRun, Confidence…
  service/     SampleFilterService, RideAnalysisService, DragDetectorService, DragAnalysisService,
               LaunchService, ConfidenceService, SessionSummaryService, RideTitleService, GeoService

app/src/main/java/br/dev/erick/giro/
  GiroApp.kt, MainActivity.kt
  config/      AppContainer, AppDatabase, NotificationChannels
  model/       entidades Room (Bike, Ride, Sample, DragSession, DragAttempt, DragAttemptResult, DragPoint), AppSettings e enums
  repository/  DAOs Room (BikeRepository, RideRepository…) e SettingsRepository (DataStore)
  service/     RecordingForegroundService, RecordingSessionService, location/ (Gnss, Replay),
               VoiceService, ExportService, BackupService, ShareCardService, StatsService, RecordService
  viewmodel/   um ViewModel por tela
  dto/         estados de tela e linhas de lista (data classes imutáveis)
  ui/          screen/, component/, chart/, theme/, navigation/
```

Regras: classe em `service` termina em `Service`; em `viewmodel`, em `ViewModel`; DAO em `repository` termina em `Repository`.

## 4. Banco (Room)

| Tabela | Colunas principais |
|---|---|
| `bike` | id, brand, model, year, displacement_cc, power_hp, weight_kg, nickname, color, photo_path, initial_odometer_km, odometer_adjustment_km, is_default, archived, created_at |
| `ride` | id, bike_id, status (`RECORDING`, `PAUSED`, `FINISHED`), started_at, ended_at, title, note, distance_m, total_time_ms, moving_time_ms, avg_speed_kmh, avg_moving_speed_kmh, max_speed_kmh, min_alt_m, max_alt_m, elevation_gain_m, max_accel_g, max_brake_g, sample_rate_hz, gap_count, recovered |
| `sample` | id, ride_id, segment, elapsed_nanos, epoch_ms, lat, lon, altitude_m, speed_mps, bearing, horizontal_acc_m, speed_acc_mps, satellites |
| `drag_session` | id, bike_id, started_at, ended_at, rollout |
| `drag_attempt` | id, session_id, bike_id, started_at, confidence (`RELIABLE`, `DOUBTFUL`, `INVALID`), issues, slope_pct, launch_source (`ACCELEROMETER`, `GPS`), max_accel_g, peak_speed_kmh |
| `drag_result` | id, attempt_id, metric_key (`speed:0-100`, `dist:402`, `brake:100-0`), time_s, end_speed_kmh, distance_m |
| `drag_point` | id, attempt_id, t_s, speed_kmh (curva para o gráfico e a sobreposição) |

`segment` sobe a cada pausa manual, para a distância não ligar o ponto de antes da pausa ao de depois. Os números do rolê ficam gravados na linha do `ride` quando ele termina (lista e recordes sem reler as amostras). Recorde = consulta (`MIN(time_s)` por métrica e moto, só `RELIABLE`; `MAX(max_speed_kmh)` dos rolês).

## 5. Gravação

1. A tela chama `RecordingForegroundService` com `ACTION_START_RIDE` ou `ACTION_START_DRAG`. Ele sobe em primeiro plano (`foregroundServiceType="location"`) com notificação fixa.
2. `GnssLocationService` pede `GPS_PROVIDER` com intervalo 0 (a maior taxa que o chip der) e assina o `GnssStatus`.
3. Cada `Location` vira `GpsSample` (tempo por `elapsedRealtimeNanos`, a mesma base do acelerômetro) e vai para `RecordingSessionService`, que:
   - descarta ponto ruim (`SampleFilterService`);
   - atualiza distância, máxima, média e pausa automática (RF10) para o painel ao vivo;
   - guarda as amostras num buffer e grava no banco a cada 3 s (RNF04: no máximo 5 s perdidos);
   - fala o resumo a cada N km (RF15).
4. Ao encerrar, `RideAnalysisService` relê as amostras e grava os números finais no `ride`.
5. **Recuperação (RF09):** `START_STICKY`; se o sistema recriar o serviço sem intent, ele retoma o rolê aberto num novo `segment`. Se não der (Android 14 não deixa abrir serviço de localização do segundo plano), a abertura do app fecha o rolê aberto com `recovered = true` e avisa.

## 6. Motor (`engine`)

### 6.1 Filtro de amostras (RF12)

Cai a amostra com precisão horizontal acima de 50 m, tempo repetido ou voltando, ou salto de posição incompatível com a velocidade informada (velocidade pela posição > velocidade Doppler + 30 m/s).

### 6.2 Análise do rolê (RF18–RF21, RF38)

- **Distância:** soma de Haversine entre amostras do mesmo `segment`, só quando a velocidade média do par passa de 0,5 m/s (o GPS parado "anda" alguns metros).
- **Tempo em movimento:** soma dos intervalos com velocidade média ≥ 3 km/h e intervalo ≤ 10 s.
- **Altimetria:** ganho com histerese de 3 m (só conta subida depois de passar 3 m do último vale).
- **Máxima confiável:** maior velocidade entre amostras com precisão de velocidade ≤ 1,5 m/s (quando informada), precisão horizontal ≤ 25 m e aceleração até as vizinhas ≤ 1,5 G. Um ponto sozinho mais de 8 km/h acima de duas vizinhas que concordam entre si só vale se o Doppler informar precisão ≤ 0,5 m/s.
- **G:** derivada da velocidade Doppler entre amostras com intervalo ≤ 2 s, média móvel de 2 intervalos, limitada a 2 G.
- **Parciais por km:** tempo do cruzamento de cada km interpolado.
- **Faixas de cor do mapa:** < 30, 30–60, 60–90, 90–120, 120–150, ≥ 150 km/h.

### 6.3 Arrancada (RF26–RF35)

**Detector ao vivo (`DragDetectorService`):** máquina de estados alimentada amostra a amostra.

| Estado | Entra quando | Tela |
|---|---|---|
| `WAIT_STOP` | Começo ou moto andando sem tentativa | "Pare a moto" |
| `ARMED` | Velocidade < 1 km/h por 2 s | "PRONTO" (verde) |
| `RUNNING` | Velocidade ≥ 3 km/h depois de `ARMED` | Velocidade grande e metas batidas |
| `FINISHED` | Parou de novo (< 1 km/h por 1 s) ou 90 s | Resultado e selo; volta a `ARMED` sozinho |

**Largada (`LaunchService`):**
- GPS: com as duas primeiras amostras em movimento (t1, v1) e (t2, v2), `a = (v2 − v1)/(t2 − t1)` e `largada = t1 − v1/a`, presa entre a última parada (t0) e t1.
- Acelerômetro (RF31): linha de base = mediana da aceleração no 1 s antes de t0; largada = primeiro instante, entre t0 − 0,5 s e t1, em que a aceleração passa a base + 1,0 m/s² por 100 ms. Se achar, vale este.
- Rollout (RF32): `largada + √(2 × 0,3 m / a₀)`.

**Cruzamentos (RF30):** velocidade linear entre amostras. Meta de velocidade: `t = ti + (V − vi)/(vi+1 − vi) × Δt`. Meta de distância: a distância é integrada pela velocidade (trapézio); dentro do intervalo `d(τ) = di + vi·τ + a·τ²/2`, resolvida para τ; a velocidade na chegada sai da mesma reta. "De X a Y" = `t(Y) − t(X)`.

**Frenagem (RF28):** depois do pico, do cruzamento de X para baixo até a parada (extrapolada a 0 pela desaceleração das duas últimas amostras); distância integrada.

**Métricas padrão:** `speed:0-60`, `speed:0-100`, `speed:60-100`, `dist:201`, `dist:402`, `brake:100-0`. Personalizadas (RF27) ficam nas preferências.

### 6.4 Selo de confiança (RF33)

| Checagem | `DOUBTFUL` | `INVALID` |
|---|---|---|
| Precisão da velocidade (mediana, quando informada) | > 1,0 m/s | > 2,0 m/s |
| Satélites usados (mínimo, quando informado) | < 6 | < 4 |
| Maior intervalo entre amostras | > 1,5 s | > 3,0 s |
| Taxa média | < 0,9 Hz | — |
| Precisão horizontal (mediana) | > 15 m | — |
| Descida entre largada e fim (só com ≥ 100 m) | > 1% | — |
| Salto de velocidade entre amostras | — | > 2 G |

O pior resultado vence; cada motivo vira uma frase na tela. Limites ajustáveis (RF58). Subida não derruba o selo (só piora o tempo).

### 6.5 Sessão (RF35)

Por métrica: melhor, média e desvio padrão das tentativas `RELIABLE`.

## 7. Telas

| Tela | Rota | RF |
|---|---|---|
| Boas-vindas e permissões | `onboarding` | RF57 |
| Início (moto atual, Gravar rolê, Arrancada, últimos rolês) | `home` | RF02 |
| Painel ao vivo | `live` | RF07, RF13–RF16 |
| Rolês (histórico com filtro) | `rides` | RF23 |
| Resumo do rolê (mapa, números, gráficos, parciais, exportar, card) | `ride/{id}` | RF17–RF22, RF45, RF46 |
| Garagem | `garage` | RF01 |
| Moto (cadastro e edição) | `bike/edit/{id}` | RF01 |
| Ficha da moto (odômetro, recordes, evolução) | `bike/{id}` | RF03, RF04, RF39, RF41 |
| Arrancada | `drag` | RF26–RF35, RF37 |
| Tentativa (curva e sobreposição) | `drag/run/{id}` | RF34, RF36 |
| Estatísticas (período e comparação) | `stats` | RF42, RF43 |
| Ajustes (voz, pausa, rollout, limites, métricas, backup) | `settings` | RF27, RF47, RF58 |

Barra de baixo: Início, Rolês, Garagem, Estatísticas. Ajustes pelo ícone do topo.

**Visual:** cara de atlas rodoviário de papel, só no claro (lê melhor ao sol no guidão). Fundo de papel `#F4F1E8`, tinta quase preta, a cor principal é o laranja-avermelhado das rodovias no mapa (`#B83C12`), com o marrom das curvas de nível e o azul de água das cartas como apoio (o verde fica só para "bom" e "recorde"). Os cartões são caixas de legenda: papel branco com um filete fino. Títulos e números em **Barlow Condensed** e o resto em **Barlow**, fontes livres (SIL OFL, licença em `app/src/main/assets/licenses`) desenhadas a partir das letras das placas de estrada. Os números ao vivo usam algarismos de largura fixa para não tremer. Os cards de compartilhar continuam escuros, porque são imagem para rede social.

## 8. Mapa

`MapView` do MapLibre dentro de `AndroidView`, estilo `https://tiles.openfreemap.org/styles/liberty` (o `dark` continua no código, mas o app é só claro). O trajeto é um `GeoJsonSource` com um trecho por faixa de velocidade e `line-color` vindo da propriedade. O cursor dos gráficos move um círculo num segundo `GeoJsonSource`. Sem internet, o trajeto aparece sobre fundo liso (RNF02).

## 9. Exportar, compartilhar e backup

- **GPX 1.1** com `ele`, `time` e velocidade na extensão `gpxtpx:speed` (Garmin TrackPointExtension v2); **CSV** com todas as colunas da amostra. Saem pela tela de compartilhar do Android (`FileProvider`).
- **Card (RF45):** `Bitmap` 1080×1920 desenhado com `Canvas`: foto da moto, trajeto, números e selo.
- **Backup (RF47):** `.zip` com o banco (depois de `PRAGMA wal_checkpoint(FULL)`) e as fotos, salvo onde o piloto escolher (Storage Access Framework). A restauração confere o cabeçalho SQLite, troca os arquivos e reinicia o app.

## 10. Testes

| Camada | Como |
|---|---|
| `engine` | Curvas sintéticas (aceleração constante, conhecida a resposta exata), ruído, buracos de sinal, trajetos gravados em CSV. Kover exige ≥ 90% de linhas |
| `app` | ArchUnit (pastas e nomes), escritores de GPX/CSV, agregação de estatísticas |
| Emulador | Build de debug com "Simular GPS" (RNF09): o `ReplayLocationService` toca um CSV de rolê ou de arrancada no lugar do GNSS |

## 11. Build e entrega

- `./gradlew test koverVerify lint assembleDebug` no CI a cada push; o APK de debug fica como artefato.
- O APK de **release** é assinado no PC com uma chave que **não vai para o GitHub** (`keystore.properties` e o `.jks` no `.gitignore`) e é anexado à release do GitHub. Toda versão nova precisa da mesma chave, senão o Android não atualiza por cima.
