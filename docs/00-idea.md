# Giro — Ideia

> **Versão:** 1.0 · **Data:** 13/12/2026 · **Status:** aprovado
> **Próximo documento:** [01-requirements.md](01-requirements.md)
> **Nome:** "Giro", de "dar um giro de moto" e do giro do motor. Ver §7.

---

## 1. Em uma frase

Um "Strava de moto" para Android, instalado por APK: grava os rolês pelo GPS, mede arrancada (0–100, retomada, 1/4 de milha) e velocidade máxima, e guarda os recordes e as estatísticas de cada moto da garagem.

## 2. Por que este projeto

- O Strava foi feito para corrida e bicicleta: não mede arrancada, não separa por moto e não liga para velocidade máxima.
- Os aparelhos de medir arrancada (Dragy, RaceBox) custam caro e só medem, sem histórico de rolê nem garagem.
- Os apps de velocímetro mostram o número na hora e não guardam nada útil.
- É um projeto diferente dos anteriores: app **nativo Android** (sensores, GPS, serviço em segundo plano), sem servidor no MVP.

## 3. Como funciona

1. **Garagem:** você cadastra as motos (marca, modelo, ano, cilindrada, potência, peso, foto) e escolhe uma como padrão.
2. **Rolê:** aperta "Iniciar" e guarda o celular (ou prende no guidão). O app grava o trajeto com a tela apagada; ao parar, mostra o mapa colorido pela velocidade, distância, tempo, média, máxima e altimetria.
3. **Arrancada:** no modo arrancada o app arma sozinho quando a moto para, dispara na largada e mede 0–60, 0–100, 60–100, 201 m e 402 m. Fala o resultado em voz alta e diz se a medição foi confiável (sinal, satélites, desnível).
4. **Recordes:** cada moto tem os seus (velocidade máxima, melhor 0–100, melhor 1/4 de milha…), com a evolução no tempo.
5. **Estatísticas:** semana, mês e ano: km, horas, rolês, máximas; comparação entre motos.
6. **Compartilhar:** um card em imagem com a moto e o resultado, pronto para o story.

## 4. Os diferenciais

| O quê | Por que é difícil (e bom de mostrar) |
|---|---|
| Medição de arrancada com GPS de celular | O GPS entrega ~1 ponto por segundo: o app usa a velocidade Doppler do GNSS, interpola o instante exato em que passou de 100 km/h e usa o acelerômetro para marcar a largada |
| Selo de confiança da medição | Precisão da velocidade, satélites, falhas de sinal e desnível entre largada e chegada decidem se o tempo vale como recorde |
| Gravação que não morre | Serviço em primeiro plano, pontos salvos no banco aos poucos, rolê recuperado se o Android matar o app |
| Motor de medição testável | Kotlin puro, sem Android, testado com curvas sintéticas e trajetos gravados (replay) |
| Pensado para quem está pilotando | Nada exige tocar no celular com a moto andando: arma, dispara e fala sozinho |

## 5. Quem usa

- **Você:** piloto, dono de uma ou mais motos.
- **Amigos (fase 2, se você quiser):** feed, curtidas e ranking só entre amigos. Isso precisa de servidor (ver decisão D1 nos requisitos).

## 6. Fora do escopo (por enquanto)

- iPhone.
- Publicar na Play Store (é APK instalado por fora).
- Ranking público de velocidade e trechos de estrada com disputa de tempo (ver §7 dos requisitos).
- Navegação curva a curva (o app grava, não guia).
- Ler dados da central da moto (OBD/CAN, rotação, marcha).

## 7. Nome

**Giro** (aprovado em 13/12/2026). Pacote `br.dev.erick.giro`.
