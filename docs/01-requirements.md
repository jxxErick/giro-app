# Giro — Requisitos

> **Versão:** 1.0 · **Data:** 13/12/2026 · **Status:** aprovado
> **Base:** [00-idea.md](00-idea.md) · **Próximo documento:** [02-design.md](02-design.md) → [03-todo.md](03-todo.md)

---

## 1. Contexto

| Hoje | Dor |
|---|---|
| Strava e parecidos gravam o rolê | Foram feitos para corrida e bicicleta: não medem arrancada, não separam por moto, escondem a velocidade máxima |
| Apps de velocímetro mostram a velocidade na hora | Não guardam histórico, recorde nem comparação entre motos |
| Dragy e RaceBox medem arrancada com GPS de 10–25 Hz | Custam caro, só medem, e o histórico fica preso no app deles |
| O velocímetro da moto | Marca a mais que a velocidade real e não guarda nada |

## 2. Objetivo

Um app Android, instalado por APK, que:

1. grava rolês pelo GPS, mesmo com a tela apagada, e mostra mapa, distância, tempos, médias, máxima e altimetria;
2. mede **arrancada** (0–60, 0–100, retomadas, 201 m e 402 m) e **frenagem** com o GPS do celular, dizendo se a medição foi confiável;
3. separa tudo por **moto** da garagem, com recordes e evolução de cada uma;
4. mostra estatísticas por período e compara motos;
5. funciona **sem internet e sem servidor** no MVP (tudo no celular).

**Não é objetivo:** navegação, ler a central da moto (OBD/CAN), iPhone, Play Store, ranking público de velocidade.

## 3. Glossário

| Termo | Significado |
|---|---|
| **Moto** | Uma moto da garagem: marca, modelo, ano, cilindrada, potência, peso, apelido, foto, km inicial |
| **Rolê** | Uma gravação do começo ao fim, ligada a uma moto (é a "atividade" do Strava) |
| **Amostra** | Um ponto do GPS: hora, latitude, longitude, altitude, velocidade, rumo, precisão da posição e da velocidade, satélites |
| **Velocidade Doppler** | A velocidade que o próprio chip GNSS calcula pelo desvio de frequência do sinal. Mais precisa que "distância ÷ tempo" entre pontos |
| **Medição** | Uma tentativa no modo arrancada: largada, cruzamentos (60, 100 km/h, 201 m…), tempos, curva de velocidade, selo de confiança |
| **Largada** | O instante em que a moto começa a andar depois de parada. Marcada pelo acelerômetro quando possível, senão pela interpolação do GPS |
| **Rollout** | Desconto de 30 cm (1 pé) no começo, padrão das pistas de arrancada. Opcional |
| **Selo de confiança** | `CONFIÁVEL`, `DUVIDOSA` ou `INVÁLIDA`, conforme sinal, satélites, falhas e desnível. Só medição confiável vira recorde |
| **Desnível** | Diferença de altitude entre a largada e o fim da medição, em %. Descida ajuda; acima de 1% a medição fica duvidosa |
| **Recorde** | O melhor valor de uma métrica (máxima, 0–100, 402 m…) por moto |
| **Tempo em movimento** | Tempo do rolê sem contar as paradas (pausa automática) |

## 4. Atores

| Ator | Pode |
|---|---|
| **Piloto** | Tudo: garagem, gravar, medir, ver histórico e estatísticas, exportar, configurar |
| **Amigo** (só se D1 = com amigos) | Ver o feed, curtir, comentar e aparecer no ranking entre amigos |
| **Sensores do celular** | GNSS (posição e velocidade), acelerômetro e giroscópio |
| **GPS externo** (opcional, C) | Aparelho Bluetooth de 10–25 Hz para medição mais precisa |

## 5. Requisitos funcionais

Prioridade: **M** = Must (MVP) · **S** = Should · **C** = Could (backlog).

### Garagem

| ID | Requisito | Prior. |
|---|---|---|
| RF01 | Cadastrar, editar e arquivar motos: marca, modelo, ano, cilindrada, potência, peso, apelido, cor, foto e km do odômetro no cadastro | M |
| RF02 | Moto padrão (a que já vem escolhida ao iniciar) e troca rápida da moto antes de gravar | M |
| RF03 | Ficha da moto: km rodados no app, nº de rolês, horas, recordes e últimos rolês | M |
| RF04 | Odômetro estimado (km do cadastro + km gravados), com correção manual | S |
| RF05 | Lembrete de manutenção por km ou data (óleo, relação, pneus) | C |
| RF06 | Registro de abastecimento e consumo médio (km/l) | C |

### Gravação do rolê

| ID | Requisito | Prior. |
|---|---|---|
| RF07 | Iniciar, pausar, retomar e encerrar a gravação; descartar com confirmação | M |
| RF08 | Gravar em segundo plano com a tela apagada (serviço em primeiro plano com notificação fixa mostrando tempo e distância) | M |
| RF09 | Salvar as amostras no banco aos poucos; se o Android matar o app ou o celular desligar, o rolê é recuperado na próxima abertura | M |
| RF10 | Pausa automática quando a moto fica parada (abaixo de 3 km/h por 5 s) e volta sozinha ao andar | S |
| RF11 | Aviso de GPS: esperar sinal bom antes de começar ("Procurando satélites…") e marcar trechos sem sinal (túnel, prédio) | M |
| RF12 | Descartar pontos ruins (precisão baixa, salto impossível de posição ou velocidade) antes de calcular distância e máxima | M |

### Painel ao vivo

| ID | Requisito | Prior. |
|---|---|---|
| RF13 | Tela de pilotagem: velocidade grande, tempo, distância, máxima do rolê e qualidade do sinal; legível ao sol (fundo claro, números grandes), tela ligada enquanto aberta | M |
| RF14 | Nenhuma ação obrigatória com a moto andando: botões grandes, e encerrar pede segurar o botão (evita toque sem querer) | M |
| RF15 | Avisos de voz: a cada X km (distância, tempo, média) e resultado da arrancada | S |
| RF16 | Modo paisagem para celular preso no guidão | S |

### Resumo do rolê

| ID | Requisito | Prior. |
|---|---|---|
| RF17 | Mapa do trajeto colorido pela velocidade, com marcação de largada, chegada e ponto da máxima | M |
| RF18 | Números: distância, tempo total, tempo em movimento, velocidade média, média em movimento, máxima, altitude mín./máx., ganho de altitude | M |
| RF19 | Gráficos: velocidade × tempo (ou × distância) e altimetria, com cursor que mostra o ponto no mapa | S |
| RF20 | Parciais por km (tempo e média de cada km) | S |
| RF21 | Aceleração e frenagem máximas do rolê, em G | S |
| RF22 | Título automático ("Rolê de domingo à tarde"), editável, com nota e moto | M |
| RF23 | Histórico de rolês com filtro por moto e período | M |
| RF24 | Detectar arrancadas dentro de um rolê comum (parou → acelerou forte) e mostrar o 0–100 delas, sem precisar entrar no modo arrancada | C |
| RF25 | Ângulo máximo de inclinação nas curvas (celular preso na moto; giroscópio + velocidade) | C |

### Modo arrancada

| ID | Requisito | Prior. |
|---|---|---|
| RF26 | Medições padrão: 0–60, 0–100 e 60–100 km/h, 0–201 m (1/8 de milha) e 0–402 m (1/4 de milha) com tempo e velocidade na chegada | M |
| RF27 | Medições personalizadas: de X a Y km/h (ex.: 80–120, 0–150) e de 0 a N metros | S |
| RF28 | Frenagem: de 100 (ou X) a 0 km/h, com tempo e distância | S |
| RF29 | Armar sozinho: quando a moto fica parada (abaixo de 1 km/h por 2 s) a tela mostra "Pronto"; dispara na largada e encerra quando bate a última meta ou a moto desacelera | M |
| RF30 | Tempo de cruzamento interpolado entre as amostras (o GPS entrega ~1 ponto/s; sem interpolar o erro chega a 1 s) | M |
| RF31 | Largada marcada pelo acelerômetro quando o celular está firme na moto; senão, pela interpolação do GPS | S |
| RF32 | Rollout de 30 cm ligável nas configurações (padrão: desligado) | S |
| RF33 | Selo de confiança em cada medição, com o motivo: precisão da velocidade, satélites, taxa de amostras, falha de sinal, desnível acima de 1% | M |
| RF34 | Resultado: tempos, curva de velocidade, G máximo, comparação com o recorde da moto ("+0,32 s do seu melhor") e resultado em voz alta | M |
| RF35 | Sessão de arrancada: várias tentativas seguidas, com a melhor, a média e a dispersão | S |
| RF36 | Sobrepor as curvas de duas medições (mesma moto ou motos diferentes) | S |
| RF37 | Aviso no primeiro uso do modo arrancada: medir só em pista ou área fechada; o piloto confirma uma vez | M |

### Velocidade máxima e recordes

| ID | Requisito | Prior. |
|---|---|---|
| RF38 | Velocidade máxima do rolê calculada só com amostras boas (precisão de velocidade dentro do limite e coerente com os pontos vizinhos); pico isolado não conta | M |
| RF39 | Recordes por moto: máxima, 0–60, 0–100, 60–100, 201 m, 402 m, frenagem 100–0, maior distância num rolê | M |
| RF40 | Só medição `CONFIÁVEL` vira recorde; aviso de "Novo recorde!" com voz | M |
| RF41 | Evolução de cada recorde no tempo (gráfico) | S |

### Estatísticas

| ID | Requisito | Prior. |
|---|---|---|
| RF42 | Totais por semana, mês e ano: km, horas, rolês, máxima, média em movimento; filtro por moto | S |
| RF43 | Comparar motos lado a lado: recordes, km, médias | S |
| RF44 | Calendário com os dias de rolê e sequência de semanas com rolê | C |

### Compartilhar, exportar e backup

| ID | Requisito | Prior. |
|---|---|---|
| RF45 | Card em imagem (story 9:16) com foto da moto, mapa e números do rolê ou da medição, para compartilhar | S |
| RF46 | Exportar rolê em GPX (abre no Strava, Google Earth) e CSV das amostras | S |
| RF47 | Backup e restauração de todos os dados num arquivo (salvar no Drive pela tela de compartilhar do Android) | S |
| RF48 | Importar GPX | C |

### Pista (track day)

| ID | Requisito | Prior. |
|---|---|---|
| RF49 | Marcar a linha de chegada no mapa e cronometrar voltas: tempo de cada volta, melhor volta, diferença ao vivo para a melhor | C |
| RF50 | Mapa offline da pista | C |

### GPS externo

| ID | Requisito | Prior. |
|---|---|---|
| RF51 | Conectar um GPS Bluetooth de 10–25 Hz e usá-lo no lugar do GPS do celular (depende de o aparelho ter protocolo aberto; precisa de spike) | C |

### Social (fase 2, só se D1 = com amigos)

| ID | Requisito | Prior. |
|---|---|---|
| RF52 | Conta e login; amigos por convite | C |
| RF53 | Feed dos rolês dos amigos, curtidas e comentários | C |
| RF54 | Ranking entre amigos por medição de arrancada confiável, separado por faixa de cilindrada | C |
| RF55 | Zonas de privacidade: esconder começo e fim do trajeto perto de casa e do trabalho | C |
| RF56 | Compartilhar localização ao vivo com um contato durante o rolê | C |

### Configurações

| ID | Requisito | Prior. |
|---|---|---|
| RF57 | Primeiro acesso guiado: permissões (localização precisa, notificações) e, em celulares que matam app (Xiaomi, Samsung, Motorola…), o passo a passo para tirar o app da economia de bateria | M |
| RF58 | Ajustes de voz, pausa automática, rollout, limites do selo de confiança (o tema é fixo no claro) | S |

## 6. Requisitos não funcionais

| ID | Requisito |
|---|---|
| RNF01 | **Plataforma:** Android 8.0+ (API 26, a primeira com precisão da velocidade no GPS). APK instalado por fora da loja: o CI gera o APK de debug a cada push; o de release é assinado no PC (a chave não vai para o GitHub) e anexado à release |
| RNF02 | **Offline primeiro:** gravar, medir, ver histórico e estatísticas sem internet. O mapa de fundo precisa de internet no MVP (trajeto aparece mesmo sem ele) |
| RNF03 | **Precisão:** velocidade vem do Doppler do GNSS, nunca de "distância ÷ tempo"; o app pede a maior taxa de GPS que o celular der e grava a taxa real em cada rolê |
| RNF04 | **Confiabilidade:** perda máxima de 5 s de amostras se o app for morto; rolê inacabado sempre recuperável; banco com migrações versionadas |
| RNF05 | **Bateria:** consumo medido no celular real; meta inicial de até 10% por hora com a tela apagada (confirmar no spike) |
| RNF06 | **Segurança na pilotagem:** nenhuma função exige toque com a moto em movimento; contraste alto; textos grandes |
| RNF07 | **Privacidade:** localização só no celular; sem anúncios, rastreadores ou analytics; nada sai do aparelho sem o piloto mandar (exportar, compartilhar, backup) |
| RNF08 | **Qualidade:** o motor de medição (filtros, interpolação, selo, recordes) é Kotlin puro, sem Android, com testes por curvas sintéticas e por trajetos gravados; cobertura ≥ 90% nele |
| RNF09 | **Testabilidade:** build de desenvolvimento com "replay" de GPX/CSV no lugar do GPS, para testar no emulador sem sair de moto |
| RNF10 | **Desempenho:** abrir o app em menos de 2 s; resumo de um rolê de 3 h (≈ 11 mil amostras) em menos de 1 s |
| RNF11 | **Idioma e unidades:** UI em pt-BR, código em inglês; km/h, km, m; datas no formato brasileiro |

## 7. Riscos de expectativa (para deixar claro na própria tela)

- **GPS de celular não é Dragy:** quase todo celular entrega 1 ponto por segundo; com interpolação e acelerômetro o tempo fica bom, mas não com a precisão de um aparelho de 10 Hz. Por isso o selo de confiança existe.
- **O velocímetro da moto marca a mais:** é normal o app mostrar uma velocidade menor que o painel. O GPS é que está certo.
- **Celulares que matam o app:** alguns fabricantes encerram apps em segundo plano mesmo com notificação fixa. O primeiro acesso ensina a liberar; mesmo assim, o rolê é recuperado (RNF04).
- **Túnel, serra e prédios:** o GPS some ou erra; o trecho aparece marcado e a medição fica `DUVIDOSA`.
- **Lugar de medir:** arrancada e velocidade máxima em via pública é infração e pode ser crime. O app avisa no primeiro uso (RF37), e por isso não há ranking público de velocidade nem disputa em trecho de estrada.

## 8. Decisões (aprovadas em 13/12/2026 com a recomendação)

| ID | Decisão | Recomendo | Por quê |
|---|---|---|---|
| D1 | Só você (tudo no celular) ou com amigos (feed e ranking, precisa de servidor, login e hospedagem)? | **Só você no MVP**; amigos como fase 2 | O app inteiro funciona sem servidor; a fase 2 vira um backend Spring no seu padrão, sem refazer nada |
| D2 | Tecnologia do app | **Kotlin + Jetpack Compose** (nativo) | GPS em segundo plano, sensores e Bluetooth são o coração do app, e no nativo são mais confiáveis. Kotlin é perto do Java. Alternativas: Flutter (Dart, linguagem nova) ou Angular + Capacitor (você já sabe, mas GPS em segundo plano por plugin é frágil) |
| D3 | Mapa | **MapLibre + OpenStreetMap** | Sem chave de API nem conta com cartão; o Google Maps exige as duas |
| D4 | Nome | **Giro** | "Dar um giro" + giro do motor. Outras: Rolê, Corta-Giro |
| D5 | Repo público ou privado | **Público** | Conta no gráfico; não há segredo no app |

## 9. Pendente com você

- Modelo do celular e versão do Android (para o teste real e para o passo a passo da bateria).
- As motos que vão para a garagem (para a massa de teste).
- Se tem ou pensa em ter um GPS externo (Dragy, RaceBox), para saber se o RF51 sobe de prioridade.
