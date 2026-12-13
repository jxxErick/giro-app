# Giro

[![CI](https://github.com/jxxErick/giro-app/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/jxxErick/giro-app/actions/workflows/ci.yml)

Um "Strava de moto" para Android: grava os rolês pelo GPS, mede arrancada (0–100, retomada, 1/4 de milha) e velocidade máxima, e guarda os recordes e as estatísticas de cada moto da garagem. Tudo fica no celular, sem servidor e sem conta.

## Instalar

Baixe o `giro-1.0.0.apk` na página de [releases](https://github.com/jxxErick/giro-app/releases) e abra no celular. O Android pede para liberar "instalar apps desconhecidos" para o navegador ou o gerenciador de arquivos na primeira vez.

Precisa de Android 8.0 ou mais novo e de GPS. O mapa usa internet; a gravação funciona sem.

## O que faz

- **Garagem:** cada moto com foto, odômetro e recordes próprios. O rolê e a arrancada contam para a moto escolhida.
- **Rolê:** gravação em segundo plano com a tela desligada, pausa automática, voz a cada km ou minuto, e tela ao vivo com velocidade, distância, tempo e inclinação.
- **Depois do rolê:** mapa com o trajeto pintado pela velocidade, gráficos de velocidade e altitude com cursor ligado ao mapa, parciais por km e título automático.
- **Arrancada:** espera a moto parar, larga sozinha pelo GPS e mede 0–60, 0–100, 60–100, 201 m, 402 m, 100–0 e o que você configurar. Cada tentativa ganha um selo de confiança (precisão do GPS, satélites, inclinação), e só as confiáveis viram recorde.
- **Recordes e estatísticas:** evolução de cada recorde, totais por semana, mês e ano, e as motos lado a lado.
- **Compartilhar:** card em formato de story do rolê ou da arrancada, e exportação em GPX (Strava, Google Earth) e CSV.
- **Backup:** um arquivo .zip com tudo (motos, rolês, arrancadas, fotos e ajustes) para trocar de celular.

> Arrancada é para pista ou lugar fechado. Na rua, respeite o trânsito e os limites.

## Como é feito

- Kotlin, Jetpack Compose e Material 3; Room para os dados e DataStore para os ajustes.
- Mapa com MapLibre e o estilo do OpenFreeMap (dados © OpenStreetMap).
- Dois módulos: `engine` (Kotlin puro: filtro de GPS, detecção de largada, métricas, confiança, com testes) e `app` (Android).
- Pastas por camada (`model`, `dto`, `repository`, `service`, `viewmodel`, `ui`), conferidas por testes de arquitetura com ArchUnit.
- O APK de debug traz rolês gravados para simular o GPS (Ajustes, "Simular o GPS"), o que permite testar tudo no emulador.

Os requisitos estão em [docs/01-requirements.md](docs/01-requirements.md), o desenho em [docs/02-design.md](docs/02-design.md) e o plano em [docs/03-todo.md](docs/03-todo.md).

## Como compilar

Precisa do JDK 17+ e do Android SDK (plataforma 37.2).

```bash
./gradlew test :app:assembleDebug
```

O APK de debug sai em `app/build/outputs/apk/debug/`. O de release precisa de um `keystore.properties` na raiz, que fica só na máquina de quem assina e nunca vai para o repositório.

## Privacidade

Os rolês ficam só no celular. O app não tem servidor, conta, anúncio nem analytics. A internet é usada só para baixar o mapa.
