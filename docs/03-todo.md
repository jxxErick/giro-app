# Giro — Plano

> **Base:** [02-design.md](02-design.md) · Marque `[x]` ao terminar. Um commit por detalhe, push a cada marco.

---

## Marco 0 — Fundação

- [x] T0.1 Gradle: módulos `engine` e `app`, catálogo de versões, wrapper
- [x] T0.2 `.gitignore`, `.editorconfig`, chave de release fora do Git
- [x] T0.3 App vazio com tema escuro, barra de baixo e navegação
- [x] T0.4 ArchUnit: pastas de camada e sufixos de nome
- [x] T0.5 CI: testes, Kover, lint e APK de debug
- [x] T0.6 README

## Marco 1 — Motor de medição (`engine`)

- [x] T1.1 Modelos: amostras, estatísticas, métricas, tentativa, selo
- [x] T1.2 `GeoService` (Haversine) e `SampleFilterService` (RF12)
- [x] T1.3 `RideAnalysisService`: distância, tempos, médias, altimetria (RF18)
- [x] T1.4 Máxima confiável (RF38), G (RF21), parciais (RF20), faixas de cor (RF17)
- [x] T1.5 `LaunchService`: largada por GPS, acelerômetro e rollout (RF30–RF32)
- [x] T1.6 `DragAnalysisService`: velocidade, distância e frenagem (RF26–RF28)
- [x] T1.7 `ConfidenceService` (RF33)
- [x] T1.8 `DragDetectorService`: máquina de estados ao vivo (RF29)
- [x] T1.9 `SessionSummaryService` (RF35) e `RideTitleService` (RF22)
- [x] T1.10 Kover ≥ 90%

## Marco 2 — Banco e garagem

- [x] T2.1 Entidades e `AppDatabase` (esquema exportado; o Room guarda os enums como texto sozinho)
- [x] T2.2 DAOs e `SettingsRepository`
- [x] T2.3 `AppContainer`
- [x] T2.4 Garagem: lista, cadastro, edição, arquivar, moto padrão (RF01, RF02)
- [x] T2.5 Foto da moto (seletor de fotos, cópia interna)

## Marco 3 — Gravação

- [x] T3.1 `GnssLocationService` (GPS_PROVIDER + GnssStatus)
- [x] T3.2 `ReplayLocationService` e CSVs de teste (RNF09)
- [x] T3.3 `RecordingSessionService`: filtro, números ao vivo, buffer, pausa automática (RF07, RF10, RF11)
- [x] T3.4 `RecordingForegroundService` e notificação (RF08)
- [x] T3.5 Recuperação de rolê interrompido (RF09)
- [x] T3.6 Boas-vindas, permissões e bateria (RF57)

## Marco 4 — Painel ao vivo

- [x] T4.1 Tela de pilotagem: velocidade, tempo, distância, máxima, sinal (RF13)
- [x] T4.2 Encerrar segurando, pausar e retomar (RF14)
- [x] T4.3 Paisagem (RF16)
- [x] T4.4 `VoiceService`: resumo a cada N km (RF15)

## Marco 5 — Resumo e histórico

- [x] T5.1 Mapa MapLibre com trajeto colorido e marcadores (RF17)
- [x] T5.2 Números do rolê (RF18, RF21)
- [x] T5.3 Gráficos de velocidade e altimetria com cursor ligado ao mapa (RF19)
- [x] T5.4 Parciais por km (RF20)
- [x] T5.5 Título, nota e troca de moto; excluir (RF22)
- [x] T5.6 Histórico com filtro por moto e período (RF23)
- [x] T5.7 Início com moto atual e últimos rolês

## Marco 6 — Arrancada

- [x] T6.1 Modo arrancada no serviço (GPS + acelerômetro)
- [x] T6.2 Tela: Pare a moto → PRONTO → correndo → resultado (RF29, RF34)
- [x] T6.3 Gravar sessões, tentativas, resultados e curvas
- [x] T6.4 Aviso do primeiro uso (RF37)
- [x] T6.5 Resultado falado e "Novo recorde!" (RF34, RF40)
- [x] T6.6 Sessão: melhor, média e dispersão (RF35)
- [x] T6.7 Tentativa: curva e sobreposição com outra (RF36)
- [x] T6.8 Métricas personalizadas e frenagem (RF27, RF28)

## Marco 7 — Recordes e estatísticas

- [x] T7.1 `RecordService`: recordes por moto (RF39, RF40)
- [x] T7.2 Ficha da moto: odômetro estimado e correção (RF03, RF04)
- [x] T7.3 Evolução de cada recorde (RF41)
- [x] T7.4 Estatísticas por semana, mês e ano (RF42)
- [x] T7.5 Comparar motos (RF43)

## Marco 8 — Compartilhar, exportar, backup e ajustes

- [ ] T8.1 Exportar GPX e CSV (RF46)
- [ ] T8.2 Card de compartilhamento do rolê e da arrancada (RF45)
- [ ] T8.3 Backup e restauração (RF47)
- [ ] T8.4 Ajustes: voz, pausa, rollout, limites do selo, tema (RF58)

## Marco 9 — Entrega

- [ ] T9.1 Teste no emulador com o replay: rolê e arrancada de ponta a ponta
- [ ] T9.2 Ícone e nome do app
- [ ] T9.3 APK de release assinado
- [ ] T9.4 Release no GitHub com o APK
- [ ] T9.5 README final

## Pendente com o Erick

- [ ] P1 Instalar o APK no celular (permitir "instalar apps desconhecidos")
- [ ] P2 Primeiro rolê de verdade e uma arrancada em lugar fechado
- [ ] P3 Medir o consumo de bateria numa hora de rolê (RNF05)
- [ ] P4 Guardar uma cópia da chave de release (`keystore/`)

## Backlog (Could)

RF05 manutenção · RF06 abastecimento · RF24 arrancadas dentro do rolê · RF25 inclinação · RF44 calendário · RF48 importar GPX · RF49–RF50 pista · RF51 GPS externo · RF52–RF56 social (fase 2)
