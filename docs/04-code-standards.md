# Giro — Padrões de código

## Idioma

- Código, nomes de arquivo, tabelas e colunas em **inglês**; comentários curtos em inglês, só quando agregam.
- Texto que o piloto vê (telas, notificação, voz) em **pt-BR**, nos `strings.xml` ou nas telas.

## Pastas

- Só pastas de camada na raiz do pacote (ver [02-design §3](02-design.md#3-pastas-camadas)); assunto vira subpasta **dentro** da camada (`service/location/`, `ui/screen/`).
- Sufixos: `*Service` em `service`, `*ViewModel` em `viewmodel`, `*Repository` em `repository`. O ArchUnit cobra.
- `engine` não importa nada do Android.

## Kotlin

- `data class` imutável para modelo e estado de tela; `val` sempre que der.
- Unidades no nome quando não for óbvio: `distanceM`, `speedMps`, `speedKmh`, `elapsedNanos`, `timeMs`.
- Internamente tudo em SI (m, s, m/s); km/h só na borda (tela, banco do `ride` e da arrancada, voz).
- Coroutines e `StateFlow` para estado; nada de `GlobalScope`.
- Sem `!!` fora de teste.

## Compose

- Tela recebe estado e lambdas; o ViewModel não conhece `Context` de tela.
- Alvos de toque com pelo menos 56 dp no painel ao vivo e na arrancada (RNF06).
- Números com vírgula decimal (`Locale("pt", "BR")`).

## Testes

- `engine`: casos com resposta exata (aceleração constante) e casos de borda (sem sinal, ruído, pico).
- Nome do teste em inglês descrevendo o comportamento: `crossing time is interpolated between samples`.

## Git

- Conventional commits em inglês (`feat:`, `fix:`, `test:`, `docs:`, `chore:`, `refactor:`, `ci:`), um por detalhe.
- Trabalho na `develop`; push a cada marco.
- Nunca commitar `keystore/`, `keystore.properties` nem `local.properties`.
