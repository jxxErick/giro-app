# Giro

[![CI](https://github.com/jxxErick/giro-app/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/jxxErick/giro-app/actions/workflows/ci.yml)

Um "Strava de moto" para Android: grava os rolês pelo GPS, mede arrancada (0–100, retomada, 1/4 de milha) e velocidade máxima, e guarda os recordes e as estatísticas de cada moto da garagem. Tudo fica no celular, sem servidor.

> **Status:** em construção. O plano está em [docs/03-todo.md](docs/03-todo.md).

## Como compilar

Precisa do JDK 17+ e do Android SDK (plataforma 37.2).

```bash
./gradlew test :app:assembleDebug
```

O APK de debug sai em `app/build/outputs/apk/debug/`.
