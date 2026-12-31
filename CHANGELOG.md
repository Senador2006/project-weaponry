# Changelog — Project Weaponry

Todas as mudanças do mod, da mais nova para a mais antiga.

## Como as versões são numeradas

`MAJOR.MINOR.PATCH` (exemplo: `1.4.2`). Cada número tem um papel:

| Número | Quando sobe | Exemplos |
|---|---|---|
| **1º — MAJOR** | **Mudanças muito drásticas.** Algo que muda o jeito de jogar, quebra mundos, configs ou a compatibilidade com versões antigas. | Refazer o sistema de combos; trocar a biblioteca de animação; mudar a versão do Minecraft; remover armas ou mecânicas |
| **2º — MINOR** | **Novas features e implementações.** Conteúdo novo que soma ao que já existe sem quebrar nada. | Uma arma nova, um encantamento, um finisher, um altar, uma opção nova na config |
| **3º — PATCH** | **Correção de bugs e balanceamento.** Nenhum conteúdo novo. | Corrigir um crash; ajustar dano, cooldown ou raridade; otimizar desempenho |

Regras:
- Quando um número sobe, os que vêm **depois** dele voltam a zero: `1.3.5` → nova feature → `1.4.0`; → mudança drástica → `2.0.0`.
- Uma versão com várias coisas usa o número **mais alto** que ela exige: features + correções = MINOR.
- A versão fica em `mod_version` no [gradle.properties](gradle.properties) e cada lançamento ganha uma tag no git (`v1.0.0`).
- Quando o formato de algum pacote de rede muda, suba também o `PROTOCOL_VERSION` em `network/ModNetwork.java` (cliente e servidor precisam ser iguais).
- Planos de uma versão grande vão em `docs/atualizacoes/v<versão>_<Nome>.md`, como os das versões 0.x.

### Checklist de lançamento

1. Atualize `mod_version` no `gradle.properties`.
2. Escreva a seção da versão neste arquivo (Adicionado / Alterado / Balanceamento / Corrigido / Desempenho).
3. Rode os testes: `./gradlew runGameTestServer` (todos precisam passar).
4. Gere o jar: `./gradlew build` (fica em `~/.gradle-builds/project-weaponry/libs/`).
5. Faça o commit, a tag `vX.Y.Z` e o push (`git push --follow-tags`).

---

## [1.4.0] — 2026-12-30 — New Animations

Todas as animações de ataque, combo e finalização refeitas, com cotovelos, joelhos e cintura que dobram.

### Adicionado
- **Dobras de verdade:** braços, pernas e tronco dobram no meio em todas as animações do jogador.
- **Ataques animados:** o clique esquerdo tem golpes próprios por arma, que se encadeiam quando você ataca em sequência: espada (3), katana (3), machado, mace, adaga, foice, bastão, duas espadas e punhos/luvas (2 cada), lança e tridente. Minerar continua com o balanço normal. Só muda o visual: alcance, dano e velocidade são os mesmos.
- **Primeira pessoa própria:** 76 movimentos feitos para a visão de dentro (ataques, estocada, parry, ataque pesado, foice, luva, katana, bastão, Lâmina do Abismo, Rompe-Terra, perks e trims), no lugar do boneco de terceira pessoa visto de dentro.
- **Floreio de perk:** quando um combo ativa o perk, o jogador comemora com um gesto curto do tipo da arma (giro da lâmina, choque das espadas, brado, giro da haste, adaga na mão, punhos batidos, puxada da corda). Espera o golpe terminar e qualquer ataque novo o interrompe.
- **Impacto nas finalizações:** a vítima reage a cada golpe (jogadores com animação própria; mobs balançam e tremem), a animação do atacante trava por um instante nos golpes fortes, um anel dourado abre no ponto do golpe e a câmera dá um tranco.
- As finalizações **começam em primeira pessoa** e a câmera sai dos seus olhos até o primeiro plano da cena.
- Config de cliente `animations`: `animatedAttacks` e `animatedAttacksFirstPerson`.
- `/betterpvp finisher <tipo> [distância] player`: a prévia com uma vítima de corpo de jogador.
- **Efeitos próprios para cada lendário**, no lugar das partículas vanilla soltas. Os cortes e anéis agora ficam deitados no plano do golpe, em vez de virados para a câmera:
  - **Lâmina do Abismo:** um arco preto e carmesim de verdade em volta do jogador; o giro são três arcos seguidos; a Fúria abre anéis no chão e solta fogo negro enquanto dura.
  - **Katana Atômica:** cada corte é uma linha de luz (a volta cruza a ida em X); o Átomo desenha no chão um círculo com órbitas que gira, e os cortes vêm de todos os lados.
  - **Tridente de Sangue:** no dreno, as gotas saem do alvo e correm até você; arremessado, ele pinga no caminho.
  - **Alabarda do Dragão:** fogo de dragão violeta na Carga e no rastro; as Asas se abrem nas costas em chamas e deixam um risco em cada ponta no voo.
  - **Rompe-Terra:** o chão racha com brilho âmbar que esfria, e a terra quebra em onda, do centro para fora.
  - **Ceifadora:** o Corte Ceifador é uma lua crescente que deixa cópias se apagando; as almas dos efeitos roubados voam até você.
  - **Besta Sônica:** a onda são anéis que se abrem um depois do outro pelo caminho e não tapam mais a mira.
  - **Martelo do Trovão:** arcos elétricos no alvo, anel no chão, faíscas correndo para o martelo na Ira do Trovão e raios saltando para os inimigos próximos.
  - **Coroa:** anel e brilhos dourados ao vestir, e um brilho de vez em quando em quem usa (não na sua primeira pessoa).
  - **Altares:** partículas e celebração do ritual na cor e no tema de cada um.
- **Efeitos próprios para cada habilidade de trim**, no lugar das partículas vanilla soltas. Ao ativar, um círculo mágico abre no chão e o símbolo da habilidade aparece sobre a cabeça, na cor do trim do peitoral. Alguns exemplos:
  - **Costa:** uma onda de verdade, com crista de espuma, rola para a frente. **Protetor:** a cúpula é feita de placas hexagonais, que acendem onde ela barra um projétil.
  - **Olho, Parafuso e Braço Direito:** feixe, raio e laço contínuos, em vez de linhas de pontos.
  - **Duna, Fluxo, Nevasca e Tempestade:** lençóis de vento girando, com areia, neve ou chuva. Quem tem área mostra a borda dela no chão.
  - **Olho do Tempo:** um relógio no chão e uma ampulheta sobre cada alvo lento. **Custos Legis:** um feixe e a balança sobre o condenado.
  - **Inferno, Costela, Silêncio, Deus do Sangue e 1 vs 100:** fogo na cor de cada um. **Piada Mortal e Horse Gambler:** confete.
- **15 gestos novos de trim:** cada habilidade tem o seu (brado, braços ao céu, soco no chão, braços cruzados, mão na testa...), em terceira e primeira pessoa. Antes todas usavam o mesmo.
- **Rituais dos altares com cerimônia (3 s):** as oferendas sobem em espiral para a arma que flutua sobre o altar, o raio cai, ela vira a lendária no ar e desce para a sua mão. Tudo é pago no começo e a lendária já existe desde então: se você morrer, sair ou estiver com o inventário cheio, ela espera sobre o altar e só você pode pegar. Config `altarCeremonyTicks` (0 = na hora, como antes).
- **Oferendas flutuando:** o que está sobre um altar sobe e gira em volta dele, em vez de ficar caído.
- **Gestos de arremesso:** kunai e dardo por cima do ombro, shuriken num corte lateral, teias e outros apetrechos por baixo. Em terceira e primeira pessoa, com as duas mãos.
- **Pose do gancho:** puxado pelo Grappling Hook, você se pendura na besta com o corpo inclinado na direção da corda e as pernas soltas, e a corda sai da mão erguida.
- **Sacar e guardar a arma das costas:** a mão vai até onde a arma está (ombro, quadril ou cintura) e volta com ela. A troca continua instantânea.
- 7 GameTests novos (300 no total).

### Alterado
- **Canhão Orbital:** em vez de marcar o bloco que você olha, a habilidade te dá a **Vara Orbital** por **20 s**. Lance o anzol (até 40 blocos) e **puxe: o ataque cai onde ele estiver**, mesmo no ar ou preso em alguém (cai no chão embaixo). O resto é igual: 2 s de aviso e 64 TNT.
  - A vara entra na mão, e o que você segurava volta para ela no fim. Com o inventário cheio, a habilidade não ativa.
  - Se você **não puxar**, a recarga de 300 s **não é gasta**. Jogar a vara fora ou guardá-la cancela a habilidade, e ela some ao morrer ou sair.
  - Config `trims.combos.orbitalCannon`: `rodTicks` é nova, e `range` agora é o alcance do anzol.
- **Dependências:** sai o Player Animation Core, entram a **Player Animation Library** (1.2.10) e o **Bendable Cuboids** (2.0.4). Troque os jars ao atualizar.
- Estocada, parry, ataque pesado, foice, luva, adaga, queda do mace e as finalizações ganharam postura de pernas, giro de tronco e cotovelos dobrados.
- **Arma nas costas:** cada tipo tem o seu lugar e tamanho. Armas longas, machados e maces cruzam as costas com a cabeça no ombro direito; a Lâmina do Abismo fica com o cabo no ombro; espadas e katanas, no quadril esquerdo; a adaga atravessa a cintura; a luva pende do cinto. Elas balançam com os passos, se afastam do corpo na corrida e na queda, acompanham o tronco que dobra e ficam por cima da capa, do peitoral e do élitro.
- **Bolsa de combate:** a tecla arremessa com a mão livre; a da arma fica parada.
- Nomes não aparecem mais em cima dos personagens durante a cena.

### Balanceamento
- **Coroa:** agora protege como um **capacete de netherite** (3 de armadura, 3 de resistência, 0,1 de resistência a recuo) e aceita **todo encantamento de capacete**, na mesa e na bigorna. Os encantamentos do capacete de ouro do ritual continuam nela. Em troca, ela passa a gastar: 407 de durabilidade, como o de netherite, e conserta com lingote de netherite. Vale para as Coroas que já existem.

### Corrigido
- O escudo ficava nas costas virado ao contrário, com a alça para fora, e o Tridente de Sangue, de cabeça para baixo.
- Arremessar pela tecla da bolsa mostrava um golpe de espada.
- Todas as teias e poças de mel na tela ficavam giradas para o mesmo lado.
- No criativo com o inventário cheio, um ritual podia apagar a lendária feita.
- Com o HUD escondido (F1), os elementos do mod continuavam na tela: ícone do trim, combo e parry, ataque pesado, furtividade, Quick Swap, bolsa de combate e placar da corrida de cavalos.
- Um capacete de ouro com trim passava o trim para a Coroa no ritual.
- As cenas começavam com a câmera mais de 1 bloco alta demais, e a visão voltava subindo do chão no fim.
- **Adaga:** a câmera da aproximação ficava dentro das costas do jogador. **Luva:** o inimigo tapava o close antes do último soco.
- **Katana:** a vítima morta parava inclinada no ar; agora cai de frente.
- Brilhos brancos que ficavam segundos na frente da câmera somem na hora.

### Técnico
- **Blockbench:** `python tools/animations/blockbench.py export` gera um `.bbmodel` por arma, e `import` traz as suas edições de volta. Veja [tools/animations/README.md](tools/animations/README.md).
- **Partículas em um plano do mundo:** `PlaneParticleOptions` (direção, inclinação, tamanho e cor) e `LegendaryEffects` (anel, círculo, fluxo...); sprites em `tools/textures/particles.py`. Cada forma custa um pacote por jogador (o círculo do Átomo custava 24).
- **Partículas dos trims:** formas em `particle/TrimVisuals`, desenho em `client/particle/TrimParticles`, sprites em `tools/textures/trim_particles.py`. As formas inteiras são vistas a até 96 blocos, e uma faísca nunca cresce na frente da câmera.
- `TrimAbility` ganhou `castAnimation()` e `symbol()`.
- `Gestures` e `AttackAnimations.playGesture` (gestos na camada dos ataques), `GrappleRenderer`, `AltarCeremony` e `AltarRenderer`; animações em `tools/animations/gestures.py`.
- `PROTOCOL_VERSION` 13 → 14 (novo `AltarCeremonyPayload`): cliente e servidor precisam da mesma versão.

---

## [1.3.3] — 2026-12-15 — Horse Gambler e Copycat

Duas combinações de trims novas, um bug do HUD corrigido e balanceamento.

### Adicionado
- **Horse Gambler** (capacete Maré, peitoral Vex, calça Fluxo, botas Costa, tudo de ouro), 120 s: uma **corrida de cavalos armada**.
  - Abre uma tela com **4 cavalos** (Relâmpago, Canela, Meia-Noite e Poeira): você escolhe o que vai **vencer** e o que vai chegar em **último** (8 s; sem escolher, é sorteado).
  - Os jogadores a até **10 blocos** recebem a mesma tela e **apostam no vencedor** (8 s; sem escolher, o cavalo é sorteado). Fechou a tela sem querer? A tecla do trim (`Y`) reabre.
  - A corrida passa no topo da tela de todos, com os cavalos galopando de verdade, e chega na ordem que você armou.
  - **Quem acertou** monta com você num cavalo da cor do vencedor, com **Velocidade III**, e ganha uma **lança com Afiação V**: é um duelo contra você.
  - **Quem errou** fica com **Lentidão I e Fraqueza I**; quem apostou no **último**, com **Lentidão III, Fraqueza II e Escuridão**. Tudo por **15 s**; depois os efeitos acabam e todos descem dos cavalos (o cavalo e a lança somem: não dá para guardar, jogar fora nem montar no cavalo dos outros).
  - **O vencedor do duelo** (quem matar o outro ou, se ninguém morrer, quem causou mais dano no outro nos 15 s) tem a **recarga zerada**, ganha **+1 de Velocidade** (IV no lugar do III) e **mais 15 s** de corrida.
- **Copycat** (capacete Elevador de ferro, peitoral Silêncio de diamante, calça Sentinela de redstone, botas Costa de ouro), 90 s: usa **o que a sua última vítima tinha**.
  - **Jogador com trim:** a habilidade do conjunto ou da combinação dele, inteira (matou alguém com Vex, usa o Vex). Matou um Copycat? Copia o que ele copiava.
  - **Jogador sem trim:** os efeitos bons que ele tinha ao morrer (força, velocidade...), com o tempo que restava (até 30 s).
  - **Mob:** o poder dele. Creeper explode sem te machucar (carregado, o dobro); enderman teleporta para onde você olha; blaze, ghast e wither atiram as bolas de fogo e caveiras deles; esqueleto, errante, pantanoso e saqueador, um leque de 5 flechas; afogado, um tridente; warden, o estrondo sônico; evocador, as presas; devastador, o rugido; golem de ferro, arremessa quem está perto; shulker faz levitar; guardião e guardião ancião dão Fadiga; breeze, um salto de vento; esqueleto wither, golpes com Definhamento; slime e cubo de magma, pulos sem dano de queda; phantom, queda lenta; zumbis, Força e Resistência; piglin bruto, hoglin, zoglin e vingador, Força II; bruxa, as poções dela. Aranha empresta a escalada da Selvagem e o vex, a habilidade do Vex.
  - Mob sem poder (uma vaca) ou nenhuma morte ainda: não ativa e não gasta a recarga.
- **Drops raros** (config `rareDrops`): o cofre da Câmara de Provação tem **5%** de chance de um **Núcleo Pesado** a mais (o do mace) e o cofre sinistro, **20%**; o afogado morto por um jogador solta o **tridente** que segura em **50%** das vezes (no vanilla, 8,5%), e os outros soltam um tridente gasto em **5%**. Página nova no Códice.
- Config `trims.combos.horseGambler` (duração, raio, tempo de escolha, de aposta e da corrida, Velocidade, Afiação e os níveis dos debuffs) e `.copycat` (`effectMaxTicks`, `powerTicks`, `breaksBlocks`, a explosão do creeper não quebra blocos por padrão).
- 4 GameTests novos (293 no total).

### Balanceamento
- **Olho:** o laser dá **4 de dano por segundo** (era 2).
- **Um Contra Cem:** um nível de Resistência e de Força **a cada inimigo** (era a cada 2), até III.
- Servidores com a config já gerada guardam os valores antigos: apague `damagePerSecond` (em `trims.eye`) e `enemiesPerLevel` (em `trims.combos.oneVsHundred`) do arquivo para valerem os novos.

### Corrigido
- O ícone da habilidade do trim e os slots do Quick Swap (combos entre armas) ficavam **um em cima do outro** à esquerda da hotbar; agora o Quick Swap fica à esquerda do trim.

### Técnico
- `PROTOCOL_VERSION` 13: pacotes novos da corrida e o `TrimState` sincroniza a habilidade que um Copycat está imitando.

---

## [1.3.2] — 2026-12-11 — Novas combinações

Oito combinações de trims novas, quatro delas inspiradas em jogadores de PvP (ClownPierce, FerreMC, Flowtives e Swight).

### Adicionado
- **Olho do Tempo** (capacete Explorador, peitoral Olho, calça Parafuso, botas Maré, tudo de esmeralda), 150 s: por **6 s**
  - o jogador **apara todo ataque** mirado nele: golpes (o atacante é jogado para cima e congelado, como no Parry, e o contra-ataque é crítico), flechas e outros projéteis, explosões e magias. O que não vem de ninguém (queda, fogo, afogamento) ainda machuca;
  - os inimigos a até **10 blocos** (jogadores e mobs hostis; animais não) ficam em **Câmera Lenta**, um efeito novo: não é Lentidão, o tempo deles corre a 40% — andar, atacar, pular, cair, minerar e usar itens (puxar o arco, comer, levantar o escudo). O pulo tem a mesma altura, só mais lento. Sair do raio devolve o tempo normal, entrar deixa lento;
  - em troca, o jogador fica com **Fraqueza I**.
- **Nevasca** (capacete e calça Ala, peitoral e botas Costa, tudo de diamante), 150 s: por **10 s**, uma nevasca a até **8 blocos** que anda com você **congela os inimigos** como a neve fina (cada vez mais lentos, a tela congelada e, depois de 2 s, 1 de dano a cada 2 s enquanto congelados; couro protege, como no vanilla), e a água sob seus pés vira gelo que derrete sozinho, como Passos Gelados. Sem contrapeso.
- **Canhão Orbital** (capacete Torre, peitoral Moldador, calça Elevador, botas Sentinela, tudo de ametista), **300 s**: marca o bloco para onde você olha (até 40 blocos; olhando para o céu, o chão no fim da mira) com anéis vermelhos e um feixe do céu; **2 s** depois, **64 TNT** caem em **anéis concêntricos** num raio de **12 blocos**, como os canhões orbitais: uma no centro e um anel a cada 3 blocos. Elas caem juntas e explodem do centro para fora, anel por anel. As mortes contam para você. Sem contrapeso, só a recarga longa.
- **Deus do Sangue** (capacete e botas Focinho de ouro, peitoral e calça Costela de redstone), 120 s: por **20 s**, Força II, e toda flecha ou fogo de artifício carregado na besta (nas duas mãos, com Tiro Múltiplo também) vira um **fogo de artifício de sangue com 7 explosões**, o máximo que a mesa de trabalho faz: 19 de dano num raio de 5 blocos.
- **Guarda Perfeita** (capacete e calça Ala, peitoral e botas Sentinela, tudo de ferro; para os jogadores de escudo do UHC), 120 s: por **10 s** o escudo levantado bloqueia **de todos os lados**, **na hora** em que sobe (sem o atraso normal) e **machado não o desativa**. Cada golpe bloqueado empurra o atacante e dá meio coração de absorção, até 4 corações. Queda e fogo ainda passam, como no vanilla. Sem contrapeso.
- **Um Contra Cem** (Fluxo de ametista nas 4), 120 s: por **12 s**, a cada **2 inimigos** a até 8 blocos (jogadores e mobs hostis; animais não), um nível de **Resistência e de Força**, até III. Contado duas vezes por segundo; a barra de ação mostra o nível.
- **Braço Direito** (capacete e calça Anfitrião, peitoral e botas Duna, tudo de ouro), 120 s: liga você por **15 s** ao **aliado do seu time** mais perto (até 16 blocos). **Metade do dano** que ele leva vem para você, com Resistência II, e quando ele apanha você dá um **impulso até ele**. Uma linha dourada liga os dois. Sem aliado por perto não ativa nem gasta a recarga.
- **Piada Mortal** (Vex de redstone, Selvagem de ouro, Vex de lápis, Selvagem de redstone: as cores de palhaço), 120 s: **4 s de invisibilidade total** e **3 cópias suas** (com sua skin, armadura e itens) correndo em direções diferentes. Quem bate numa cópia leva confete na cara, fica **cego por 3 s** e **perde meio coração para você**; a cópia some.
- Config `trims.combos.timeEye`: ligado, recarga, duração, raio, `timeScale` (a velocidade do tempo deles) e o nível da Fraqueza.
- Config `trims.combos.blizzard` (duração, raio, `freezeSeconds`, `iceRadius`), `.orbitalCannon` (`range`, `delayTicks`, `radius`, `ringSpacing`, `ringDelayTicks`, `breakBlocks`, ligado por padrão), `.bloodGod` (duração, `strengthLevel`, `fireworkExplosions`, até 256), `.perfectGuard`, `.oneVsHundred`, `.rightHand` e `.deadlyJoke`.
- Ícone próprio para o efeito Câmera Lenta.

### Alterado
- **Códice:** o selo AJUSTADO agora vale só na versão da mudança (o Vex e o Proteção da 1.3.1 não aparecem mais como ajustados).

---

## [1.3.1] — 2026-12-09 — Combinações de trims

Balanceamento de dois trims e as primeiras **combinações**: um padrão **e** um material certos em cada peça dão uma habilidade própria (mais virão).

### Adicionado
- **Combinações de trims:** com as 4 peças certas (padrão e material de cada uma), a tecla **`Y`** usa a habilidade da combinação, que vem **no lugar** da do conjunto (4 Silêncio de netherite é o Silêncio Absoluto, não o Silêncio). Aquecimento, recarga própria, HUD e dica na armadura ("Combinação Inferno") funcionam como nos conjuntos.
  - **Inferno** (capacete e peitoral Costela de redstone, calça Costela de ouro, botas Silêncio de ouro), 120 s: 20 s de Resistência II e Força II; todo golpe do jogador, de perto ou de longe (flechas, bestas, tridentes), põe fogo no inimigo por 5 s, e os projéteis dele saem pegando fogo.
  - **Silêncio Absoluto** (Silêncio de netherite nas 4), 180 s: 10 s de **invisibilidade total** (corpo, armadura, itens, nome e sombra; mobs perdem o jogador) que atacar, apanhar ou trocar de item **não** quebra, e Força II. A Sentinela, a bolsa de tinta brilhante e o Brilho ainda revelam.
  - **Tempestade** (capacete Fluxo, peitoral Maré, calça Duna, botas Explorador, tudo de lápis), 120 s: por 15 s chove num raio de **10 blocos** em volta do jogador (só ali: o clima do mundo não muda); a chuva dá 1 de dano por segundo nos inimigos dentro, o jogador usa **Correnteza** fora d'água, e todo inimigo que ele acerta dentro da chuva leva um **raio** (+5 de dano; o raio é só visual, não põe fogo nem acerta mais ninguém).
  - **Custos Legis** (capacete Silêncio, peitoral Olho, calça e botas Costela, tudo de ametista), 120 s: **só** para jogadores com a tag `CustosLegis` (`/tag <jogador> add CustosLegis`) e operadores. Os outros jogadores a até 24 blocos recebem **Fraqueza** por 30 s conforme o **karma**: 1 nível a cada 10 criaturas inofensivas (qualquer mob que não seja monstro, menos o boneco de treino) ou jogadores que mataram (10 = Fraqueza I, 20 = II, 30 = III...).
- **Karma:** contado por **períodos de 10 dias** do Minecraft, iguais para todos, que começam nos dias múltiplos de 10 (0, 10, 20...); a contagem zera a cada período. O número é invisível: só aparece como a Fraqueza. Salvo no jogador e mantido na morte.
- **Comando `/projectweaponry killfeed <alvos> [mortes]`** (OP): dá a jogadores ou **manequins** um karma de teste (mortes no período atual; `0` limpa) e, sem número, mostra o karma, o nível de Fraqueza que ele daria e o dia em que zera. O Custos Legis também julga os manequins por perto: o manequim mostra o kill feed ao recebê-lo e o veredito ("Julgado: Fraqueza III (karma 30)" ou "inocente") ao ser julgado.
- **Códice (o novo guia):** clicar com o guia na mão abre uma tela interativa no lugar do livro, focada em mostrar cada função do mod:
  - **9 abas:** Novidades (o que a versão atual trouxe ou ajustou), Movimento, Combate, Armas, Gadgets, Altares e lendárias, Trims, Combinações, Servidor e treino. Cada aba tem a sua cor.
  - **Lista com busca:** digitar em qualquer lugar (ou `Ctrl+F`) procura em todas as abas, pelo nome e pelo texto. Selo verde **NOVO** nas funções da versão atual e laranja **AJUSTADO** nas que mudaram (Vex, Proteção, comandos).
  - **Página de cada função:** ícone grande, desde qual versão existe e um **suporte de armadura que gira** (arraste para girar e inclinar) vestindo ou segurando o item: os trims aparecem com o desenho na armadura e as combinações com as 4 peças certas.
  - **Teclas reais:** as teclas aparecem como estão em Controles (trocou o Dash para F, o códice mostra F).
  - **Números do servidor:** nos 18 trims e nas 4 combinações, nível, recarga, duração e cargas vêm do servidor em que você está, com aviso quando estão desligados. Trims e combinações são lidos do próprio jogo, então os futuros aparecem sozinhos.
  - **"Veja também":** atalhos entre funções ligadas, com histórico (botão ◀, `Backspace` ou o botão "voltar" do mouse).
  - **Navegação pelo teclado:** ↑↓ escolhe, ←→ troca de aba, `PgUp`/`PgDn` rola a página. O códice lembra onde você parou.
  - Textos em pt_br e en_us. O atril (Torre do Vento) continua mostrando as páginas do livro, que ganharam "Combinações" (16); "O servidor decide" vai para a 17.
- **Config:** seção `trims.combos` (`inferno`, `absoluteSilence`, `storm`, `custosLegis`), com liga/desliga, recarga e todos os números; desligar uma combinação devolve a habilidade do conjunto (o Silêncio, no caso do Silêncio Absoluto). `karmaWindowDays` muda o tamanho do período.
- 5 GameTests novos (280 no total). O `bolt_chains` foi compactado para caber na própria célula da grade de testes (com mais testes, a barreira do vizinho cortava a linha do raio).

### Balanceamento
- **Vex:** 6 vexes (eram 4); cada um continua atacando uma vez por segundo.
- **Proteção:** Resistência III dentro da cúpula (era IV).

### Alterado
- `PROTOCOL_VERSION` 12 (a Furtividade sincroniza se a invisibilidade é a do Silêncio Absoluto): cliente e servidor precisam estar na 1.3.1.

### Observações
- Configs já criadas guardam os números antigos: em `betterpvp-server.toml`, mude `trims.vex.count` para `6` e `trims.ward.resistanceLevel` para `3` (ou apague as duas linhas para voltar ao padrão).

---

## [1.3.0] — 2026-12-07 — Trims for the Win

Cada padrão de trim de armadura vanilla ganha uma habilidade ativa, com cara de magia. Plano e testes: [v1.3.0_Trims_for_the_Win.md](docs/atualizacoes/v1.3.0_Trims_for_the_Win.md).

### Adicionado
- **Habilidades de trim:** com as **4 peças** da armadura com o **mesmo padrão** de trim (qualquer material, qualquer armadura que aceita trim), a tecla **`Y`** usa a habilidade do conjunto. Um conjunto recém-completo aquece por **10 s**; tirar uma peça acaba com a habilidade. Cada padrão tem a sua **recarga**, que começa quando a habilidade termina e fica na morte. Sem alvo ou sem espaço, nada acontece e a recarga não é gasta.
- Nenhuma habilidade dá buff a outro jogador; o time do placar e os próprios bichos domados não são acertados. Chefes levam dano, mas não controle. Nada quebra nem coloca bloco.
- **Nível I — Comum (45 s):**
  - **Costa:** uma onda de 5 × 3 que anda 12 blocos, empurra e dá Lentidão III que cai para II e I em 5 s.
  - **Sentinela:** Brilho por 10 s nos inimigos a até 24 blocos, acaba com Furtividade e Invisibilidade; flechas e virotes do jogador causam +20% em quem brilha.
  - **Selvagem:** 15 s escalando paredes, com Salto II e Regeneração I.
  - **Duna:** tempestade de areia de raio 4 que anda junto por 8 s: Lentidão II e 1 de dano por segundo nos inimigos, e projéteis que entram perdem 70% da velocidade.
- **Nível II — Incomum (60 s):**
  - **Vex:** 4 vexes por 15 s, que atacam o alvo do jogador uma vez por segundo cada; metade do dano em jogadores.
  - **Olho:** laser de 10 s (2 de dano por segundo, 16 blocos) que gasta 6 de durabilidade de cada peça do alvo por acerto (ou do escudo, se ele bloqueia de frente); o jogador fica com Lentidão VI.
  - **Explorador:** teleporte de 8 blocos para onde olha, sem dano de queda, com **2 cargas**.
  - **Moldador:** uma torre de terracota de 4 blocos sobe debaixo do jogador e o leva junto, por 12 s; as ameias param os projéteis vindos de baixo; 40 de vida. Precisa de espaço.
  - **Ascendente:** lança 10 blocos para cima com Queda Lenta e joga para longe quem está a 3 blocos.
  - **Anfitrião:** Regeneração III por 6 s (~5 corações).
- **Nível III — Raro (90 s):**
  - **Maré:** chove por 40 s (se o céu estava limpo); Velocidade II na terra e Graça do Golfinho na água.
  - **Focinho:** investida de 8 blocos; quem está no caminho leva 6 de dano e é jogado para cima e para a frente; metade do dano recebido e nenhuma repulsão durante a investida.
  - **Costela:** 15 s em que os golpes corpo a corpo dão Wither II por 4 s; imune a fogo e Wither.
  - **Parafuso:** um raio que pula entre até 4 inimigos, 4 de dano cada, o dobro em quem está molhado.
  - **Fluxo:** tornado de raio 3 por 6 s onde o jogador mira: puxa os inimigos para o meio, levanta, fere e joga os projéteis para fora.
- **Nível IV — Épico (120 s):**
  - **Proteção:** cúpula de raio 4 por 8 s; projéteis de fora não entram (ela aguenta 40 de dano), o jogador tem Resistência IV dentro, e inimigos que entram são empurrados e ficam lentos.
  - **Pináculo:** 6 balas de shulker que perseguem os inimigos a até 16 blocos: 6 de dano e Levitação por 2 s cada.
- **Nível V — Lendário (180 s):**
  - **Silêncio:** 20 s de Força III, com os golpes corpo a corpo ignorando 10% da armadura; Escuridão por 10 s nos inimigos a até 16 blocos e em todo inimigo que o jogador acerta.
- **HUD:** o ícone do molde à esquerda da barra, com a recarga, o aquecimento, a duração e as cargas do Explorador.
- **Dica na armadura:** "Conjunto Costa (3/4) · Comum" e, com as 4 peças, a habilidade, a tecla e o que ela faz.
- Animação de conjurar (as duas mãos empurradas para a frente, 0,5 s; só os braços e o tronco, então dá para correr e cair durante ela) e círculo mágico de partículas na cor do material do trim do peitoral ao ativar; sons e partículas vanilla (Warden, Vex, Brisa, Shulker, Hoglin...).
- **Livro-guia:** capítulo "Trims" com os níveis (páginas 12 a 15).
- **Config:** seção `trims`, com o interruptor geral, o aquecimento e, por trim, liga/desliga, recarga e todos os números.
- 25 GameTests novos (275 no total).

### Alterado
- `PROTOCOL_VERSION` 11 (ação nova `TRIM_ABILITY` e o anexo `betterpvp:trims`): cliente e servidor precisam estar na 1.3.0.

### Observações
- No 26.2 o clima é um só para o servidor: a chuva da Maré vale em todas as dimensões que têm clima. `trims.tide.changeWeather` desliga.
- Ajustados durante a produção: Vex (4 vexes, um ataque por segundo), Proteção (Resistência IV, era II) e Pináculo (6 balas de 6 de dano, eram 5 de 4).

---

## [1.2.0] — 2026-12-05 — Samurais e Ninjas

Armas orientais, arremessáveis com cargas, uma estrutura nova e a Katana Atômica. Plano e testes: [v1.2.0_Samurai_and_Ninjas.md](docs/atualizacoes/v1.2.0_Samurai_and_Ninjas.md).

### Adicionado
- **Comando `/projectweaponry`** e o **livro-guia** (`/projectweaponry guide`, para qualquer jogador; não dá um segundo guia). O texto do guia vem das traduções, então ele se atualiza junto com o mod. O guia também fica na aba do mod e num atril da Torre do Vento.
- **Katana** (7 tiers): rápida e leve (ferro: 5 de dano, 2,0 golpes/s). Botão direito: **Corte**, que avança até 2 blocos e corta o primeiro alvo à frente; recarga de 0,6 s. Combo **Iaido** (5 acertos): o Corte recarrega na metade do tempo por 10 s. Finisher próprio: o saque atravessa o alvo, e ele só cai quando a lâmina volta para a bainha. Na cintura, aparece embainhada.
- **Bastão** (7 tiers): alcance de 4 blocos (ferro: 4 de dano, 1,6 golpes/s). Botão direito: **Varrida**, que acerta todos num arco de 120° e empurra para longe (nunca para cima). Combo **Dispersão** (5): a próxima Varrida empurra o dobro e derruba escudos erguidos por 2 s. Finisher próprio: quatro golpes e uma varrida baixa. Segurado como a lança, nas costas na diagonal.
- **Kunai** (5 cargas, 3 de dano) e **Shuriken** (10 cargas, 2 de dano): arremessados com o botão direito, cada arremesso gasta uma carga. Atravessam o primeiro alvo, caem no chão e devolvem a carga a quem passa por cima. Em 0 cargas o item fica no slot, escurecido. Arremessos no criativo não deixam nada no chão.
- **Papéis de arremesso** (papel + pólvora / bolsa de tinta / Novelo de Teia → 2), enrolados na kunai ou na shuriken por 3 arremessos: **Explosivo** (só kunai; estouro pequeno que não quebra blocos), **Tinta** (nuvem de tinta menor) e **Teia** (Enredado por 1 s).
- **Encantamentos:** **Slash** (katana, III), **Posture** (bastão, III) e **Augment** (shuriken, V: um shuriken a mais por nível, em leque; o mesmo alvo leva no máximo 3 de um arremesso; só na Torre do Vento).
- **Torre do Vento:** pagode de bambu nas selvas de bambu, com baús de papéis, kunais e shurikens; no terraço, o **Altar do Vento**, um baú com papéis explosivos e um livro de Augment, e um atril com o guia. A **Bússola do Vento** sai nos baús de templo da selva (20%).
- **Katana Atômica** (ritual no Altar do Vento: katana de netherite + estrela do Nether, 4 fragmentos de eco, 8 cargas de vento, 4 blocos de ametista, 8 pólvoras; 5 corações; à noite). 8 de dano, 1,6 golpes/s. Botão direito: **Corte Duplo**, que atravessa o alvo e volta cortando de novo. Combo **Átomo** (5): a volta seguinte abre um círculo de 5 blocos de raio por 5 s em que o dono some e fica preso, e todos os outros lá dentro também ficam presos (andar para fora puxa de volta) e levam uma barragem de cortes (máx. 12 por alvo); só um empurrão tira alguém de lá, e um empurrão que tira o dono acaba com o círculo. Um Corte Duplo que erra volta à pose normal em vez de ficar parado no fim do corte. É um item especial (anunciado, cai na morte).
- Mobs que nascem com espada podem nascer com katana ou bastão (`mobSpawnKatanaStaff`); katana e bastão aceitam Revestimentos e a Pedra de Amolar.
- Animações novas (`tools/animations/samurai.py`) e texturas novas (`tools/textures/samurai.py`, Altar do Vento em `altars.py`, Torre em `tools/structures/wind_tower.py`).
- Visual: katanas curvas desenhadas à mão (empunhadura trançada, tsuba oval, habaki; a de madeira é um bokken), bainha laqueada com boca e ponteira do tier; bastão de bambu com nós e ponteiras do tier, com textura própria na mão (como as lanças vanilla); kunai em folha com nervura, cabo de cordão e argola.
- **Katana Atômica em 3D** (`tools/textures/atomic_katana.py`): lâmina curva de "aço do vazio" com estrelas, sulco violeta e hamon que brilham no escuro, fio de plasma ciano; tsuba octogonal com anel brilhante e um átomo em cada face; bainha branca com faixas ciano na cintura.
- 32 GameTests novos (250 no total).

### Alterado
- `/betterpvp` continua funcionando nesta versão, mas o comando agora se chama `/projectweaponry`.
- `PROTOCOL_VERSION` 10 (pacotes de ação novos): cliente e servidor precisam estar na 1.2.0.

### Observações
- Receitas da kunai (ferro + sílex + linha) e da shuriken (ferro + pepita) mudaram em relação ao plano, porque ferro + sílex já é o isqueiro e um lingote sozinho já vira pepitas.
- Os sons do Corte e da bainha reaproveitam os do finisher da espada, com outro tom.

---

## [1.1.0] — 2026-12-02 — Battle Gadgets

Itens de combate de apoio feitos com materiais vanilla. Plano e testes: [v1.1.0_Battle_Gadgets.md](docs/atualizacoes/v1.1.0_Battle_Gadgets.md).

### Adicionado
- **Dardos de Sílex:** 2 sílex + graveto + pena = 4. Arremessados com o botão direito, sem arco: rápidos, ~2 de dano e uma recarga curta própria. Acertando **pelas costas**, o alvo sangra. Cravam e são pegos de volta como flechas. Não contam para combos nem abrem finisher.
- **Novelo de Teia:** 4 linhas em volta de uma bola de slime = 2. Arremessado como bola de neve. Quem é acertado fica **Enredado** por 2 s: 70% mais lento, sem pular, sem Dash, Double Jump nem Slide. Um golpe recebido solta na hora (o Sangramento não). Acertando o chão, deixa uma teia por 5 s que prende o primeiro que pisar nela; atacar a teia a rasga. Nunca coloca um bloco de teia. Chefes não são presos.
- **Bolsa de Tinta:** papel + linha + bolsa de tinta = 2. Estoura numa nuvem de tinta de lula (raio 3,5, 6 s; 50% maior debaixo d'água). Dentro dela todos ficam cegos, e os mobs perdem quem está lá dentro e não conseguem mirar de novo enquanto ele estiver lá. Com a **adaga** na mão, entrar na nuvem dá Furtividade na hora. Uma carga de vento sopra a nuvem embora.
- **Bolsa de Tinta Brilhante:** papel + linha + bolsa de tinta brilhante = 2. A resposta à tinta e à adaga: estoura num clarão que dá Brilho por 8 s em raio de 4 blocos, acaba com a Furtividade e a Invisibilidade e apaga as nuvens de tinta.
- **Estilhaços de Espeleotema:** sílex + espeleotema pontudo = 4. Arremesso curto; espalha um campo de 3 × 3 blocos que fica 30 s no chão. Quem pisa toma 1 de dano por segundo (de "estalagmite", com o crédito para quem jogou) e fica lento; correndo ou de Slide, também sangra. Agachado passa ileso, e pulando por cima escapa. No máximo 3 campos por jogador; a água leva o campo embora. O dano não solta quem está Enredado: o Novelo + Estilhaços combinam.
- **Revestimentos de Lâmina:** quatro potinhos feitos com ingredientes de poção e um frasco de vidro. Com o revestimento numa mão e uma arma corpo a corpo na outra, o botão direito reveste a arma: os próximos **5 golpes** carregam o efeito, e o frasco volta.
  - **Incendiário** (pó de blaze + bola de slime): fogo por 4 s.
  - **Venenoso** (olho de aranha fermentado + bola de slime): Veneno I por 3 s.
  - **Gélido** (bola de neve + gelo compactado): Lentidão II por 2 s e a tela de gelo, sem o dano do congelamento.
  - **Serrilhado** (cacto + sílex): Sangramento.
  - Um por arma (outro troca o atual). Não soma com o encantamento parecido (o fogo mais longo fica). A dica da arma mostra quantos golpes faltam. As armas dos altares não aceitam revestimento.
- **Frasco de Mel:** garrafa de mel + pólvora = 1. Estoura numa poça de mel de 3 × 3 blocos que fica 8 s no chão. Quem está nela fica **Grudado**: 60% mais lento, com metade do pulo, sem correr e sem Dash, Double Jump nem Slide, até sair da poça. Diferente da teia, um golpe **não** solta: o jeito é sair andando. Não dá dano. No máximo 2 poças por jogador; a água leva a poça embora. Chefes não grudam.
- **Pedra de Amolar:** arenito + sílex = 1. Com a pedra numa mão e uma arma corpo a corpo na outra, o botão direito afia a arma: **+1,5 de dano** nos próximos **10 golpes**. A pedra não é gasta de uma vez: tem 16 usos, como uma ferramenta. Afiar de novo recomeça a contagem. Soma com um Revestimento (são coisas separadas). A dica da arma mostra quantos golpes faltam. As armas dos altares não podem ser afiadas.
- **Bolsa de Combate:** 3 couros, linha e um lingote de ferro. Guarda **3 pilhas** de gadgets arremessáveis (Dardos, Novelo, as duas Bolsas de Tinta, Estilhaços e Frasco de Mel) num espaço só. Enche como a trouxa vanilla (clique com o gadget em cima dela; botão direito tira o último). Com a bolsa na barra ou na outra mão:
  - **`Z`** arremessa o gadget escolhido **sem tirar a arma da mão** (a mesma recarga e o mesmo arremesso do botão direito);
  - **`H`** escolhe o próximo gadget.
  - Um painel à direita da barra mostra os gadgets da bolsa, o escolhido em destaque, a quantidade e a recarga. As teclas ficam em Opções → Controles → Project Weaponry.
- **Gadgets nos baús** (15% por baú, `gadgets.lootChance`):

| Gadget | Baús |
|---|---|
| Dardos de Sílex (4 a 8) | Posto de saqueadores, masmorra |
| Bolsa de Tinta (1 a 2) | Naufrágio (suprimentos), ruína oceânica pequena |
| Novelo de Teia (1 a 2) | Mina abandonada |
| Um Revestimento de Lâmina, sorteado | Bastião, Cidade Antiga |
| Pedra de Amolar (1) | Armeiro e ferramenteiro das aldeias |
| Frasco de Mel (1 a 2) | Casas das aldeias de planície e de savana |

- **Recarga compartilhada** dos arremessáveis de efeito (1,5 s: as duas Bolsas, o Novelo, os Estilhaços e o Frasco de Mel). Os Dardos têm a sua.
- **Aba própria no criativo:** "Project Weaponry", depois das abas vanilla, com o ícone da Ceifadora. Tem tudo o que o mod adiciona, em grupos: adagas, foices e luvas (de madeira a netherite), as armas especiais e a Coroa, cada altar com a sua bússola, os gadgets, a bandagem e o boneco de treino, e os livros encantados de todos os encantamentos do mod em todos os níveis. Os itens do mod saíram da aba Combate vanilla (continuam na busca). Um GameTest garante que todo item novo apareça na aba.
- **Config `gadgets`:** liga/desliga dos gadgets, a recarga compartilhada, a chance nos baús e os números de cada gadget (raios, tempos, dano, golpes). Chefes e mobs grandes (`#betterpvp:gadget_immune`) não são presos nem cegados pelos gadgets de controle.
- **Bússola do Altar:** cada altar tem a sua (8 variantes, com a borda na cor do altar). No inventário ela **mira sozinha** no altar daquele tipo mais próximo e mira de novo quando você viaja para outra região. Clicar com o botão direito força a busca na hora e mostra a distância. A dica da bússola diz onde o altar costuma ficar. Fora da dimensão do altar, a agulha gira sem parar.
- **Não tem receita:** a bússola só aparece em baús de estruturas vanilla, com 20% de chance por baú (`altarCompassChance` na config):

| Bússola | Onde achar |
|---|---|
| Altar de Sangue | Naufrágio (baú do tesouro), ruína oceânica grande, tesouro enterrado |
| Altar do Ceifador | Cidade Antiga, biblioteca da Fortaleza |
| Altar do Abismo | Fortaleza do Nether, Bastião, portal em ruínas |
| Altar Real | Templo do deserto, templo da selva |
| Altar da Terra | Mina abandonada, masmorra |
| Altar do Trovão | Posto de saqueadores, mansão da floresta |
| Altar do Eco | Câmaras de Teste (corredor e suprimentos) |
| Altar do Dragão | Cidade do End, corredor da Fortaleza |

### Desempenho
- A busca **não trava o servidor**. O `/locate` vanilla faz tudo de uma vez: para cada lugar possível ele **espera** o disco e gera os chunks candidatos. No mundo de teste isso travou o servidor de 146 a 538 ms por busca. A bússola percorre os mesmos anéis em volta do jogador em duas etapas:
  - **Disco, sem esperar:** pede de uma vez, para o anel inteiro, o que foi salvo em cada lugar e só olha as respostas quando elas chegam.
  - **CPU, no máximo 2 ms por tick** somando todas as buscas: chunks nunca gerados passam pelo mesmo teste da estrutura, sem gerar nada.
- Medido: ~2–5 ms por tick enquanto busca, com picos raros de 20–56 ms (um único teste de estrutura). O altar encontrado é o mesmo do `/locate` vanilla, ou um mais perto: o vanilla para no primeiro altar que vê no anel, a bússola escolhe o mais próximo. O resultado fica guardado por 5 minutos por região, então buscar de novo ali (ou outro jogador) não custa nada. Alcance: `altarCompassRadius` (12 anéis; cada anel fica 32–48 chunks além do anterior).

### Alterado
- **Atordoado agora bloqueia Dash, Double Jump e Slide**, como o Enredado e o Grudado. Antes ele só tirava o pulo e o escudo, e dava para sair do Quebra-Guarda ou do Abalo com um Dash. Dá para voltar ao jeito antigo com `movement.stunBlocksMovement = false`.
- Os GameTests saíram de um arquivo só (3.762 linhas) para um por assunto em `gametest/` (`CoreGameTests`, `SwapGameTests`, `DaggerGameTests`, `ScytheGloveGameTests`, `SpecialWeaponGameTests`, `AltarGameTests`, `GadgetGameTests`), com o que eles dividem em `GameTestSupport`.

### Corrigido
- **Altares do Ceifador e do Eco selados na rocha:** os dois nascem no subsolo e às vezes nenhuma caverna encostava neles. Agora, logo depois de gerar o altar, o mundo cava um túnel de 2 × 3 da câmara até a caverna mais perto (até 20 blocos). Vale para mundos e chunks novos; altares já gerados não mudam.
- O código não usa mais APIs do NeoForge marcadas para remoção: o jogador falso dos GameTests (`makeMockServerPlayerInLevel`, 36 usos), o acesso aos registros na recarga dos rituais e da tabela da Ceifadora (agora pelo contexto da recarga, que também enxerga as tags novas) e a posição da tela do inventário no BackSlot.
- O GameTest `thunder_hammer_no_target` falhava às vezes: os jogadores falsos de todos os testes ficam no mesmo ponto do mundo, e o martelo mirava um deles. Agora o jogador fica na área do próprio teste.
- Primeira versão de teste da bússola: ela só procurava ao ser usada, então no inventário a agulha girava como a bússola vanilla no Nether.
- O GameTest `reaper_uppercut_bleeds` falhava às vezes: ele contava os Cortes Ceifadores de **todos** os testes que rodavam junto. Agora conta só os do próprio jogador (`GrimReaper.flying(player)`).

### Rede
- `PROTOCOL_VERSION` 8 → 9 (ações novas da Bolsa de Combate, componentes e estados sincronizados novos). Clientes e servidores 1.0.x não conectam com a 1.1.0.

---

## [1.0.1] — 2026-11-30

### Alterado
- O mod agora se chama **Project Weaponry** (antes Better PvP): nome na lista de mods, categoria de teclas, telas de config, descrição e documentação. O repositório é `Senador2006/project-weaponry`.
- O **ID do mod continua `betterpvp`**. Itens, blocos, encantamentos, altares e os arquivos de config (`betterpvp-server.toml`, `betterpvp-client.toml`) não mudam, então mundos e configs da 1.0.0 seguem funcionando. A rede é a mesma (`PROTOCOL_VERSION` 8): cliente 1.0.0 conecta em servidor 1.0.1.

---

## [1.0.0] — 2026-11-30

Primeira versão estável. Junta tudo das versões 0.x e passa a seguir o esquema de versões acima.

### Conteúdo
- **Armas:** estocada da espada, empunhadura dupla, mace com corrente, Heavy Attack do machado, lança, tridente, arco e besta. Da 0.3.0, as armas novas: adaga (furtividade e golpe pelas costas), foice (Uppercut) e luva (soco pesado e Barragem).
- **Movimentação:** Dash, Double Jump e Slide.
- **Encantamentos (18):** backstabbing, boxing, chain, dash, disable, double_arrow, double_jump, dual_blade, fast_pull, grappling_hook, heavy_slash, pull, reach, silent, slide, stab, uppercut, wall.
- **Combos e perks**, com HUD, e **finishers em cutscene** para todas as armas comuns.
- **Parry e Riposte**, Sangramento e Bandagem, e o boneco de treino.
- **Duplas e Trocas Rápidas** (Guardião, Muralha, Main-gauche, Gêmeas, Brigão, Ceifa e as trocas) e o BackSlot visual.
- **Armas especiais:** Ceifadora, Tridente de Sangue, Rompe-Terra, Lâmina do Abismo, Martelo do Trovão, Besta Sônica e Alabarda do Dragão, além da Coroa. Cada uma sai do ritual do seu **altar** (8 estruturas raras no mundo).

### Desempenho
- Efeitos desenhados ponto a ponto agora mandam **um pacote de rede** por jogador, em vez de um por ponto (`util/ParticleBurst`). Valeu para o Terremoto, o crescente da Ceifadora, a onda sônica, a corrente do Mace, o rastro da Alabarda, o arco da Lâmina do Abismo e o fio de sangue do Tridente. O Terremoto caiu de até ~120 pacotes para 1. O visual não muda, e clientes sem o mod continuam recebendo os pacotes vanilla.
- Altares: `max_distance_from_center` caiu de 80 para 16. O jigsaw trabalhava com um volume de 161×161 blocos a cada altar gerado; agora são 33×33.

### Corrigido
- Os 8 NBTs de altar tinham o bloco de estrutura (modo SAVE) salvo junto, e isso deixava um bloco solto de terreno num canto da estrutura. Removido com `tools/structures/clean_structures.py`, e um GameTest impede que volte.

### Rede
- `PROTOCOL_VERSION` 7 → 8 (pacote novo `particle_burst`). Clientes e servidores 0.x não conectam com a 1.0.0.

### Pendências conhecidas
- Ainda falta o teste manual no jogo das versões 0.2.0, 0.3.0 e 0.4.0, e a revisão de balanceamento da 0.3.0 (ver `docs/atualizacoes/`).
- ~~Os altares do Ceifador e do Eco podem nascer selados dentro da rocha.~~ Corrigido na 1.1.0.
- ~~Vários GameTests usam `makeMockServerPlayerInLevel`, que o NeoForge marcou para remoção.~~ Corrigido na 1.1.0.

---

## Versões de desenvolvimento (0.x)

- **0.4.0 — Armas especiais:** as 7 armas especiais, a Coroa, os altares e os rituais. [Plano](docs/atualizacoes/v0.4.0_Armas_Especiais.md)
- **0.3.0 — Armas novas:** adaga, foice, luva, Sangramento, Bandagem, o encantamento Silencioso e as duplas Main-gauche, Gêmeas, Brigão e Ceifa. [Plano](docs/atualizacoes/v0.3.0_Armas_Novas.md)
- **0.2.0 — Duplas e Trocas Rápidas:** a base da troca, o boneco de treino, Guardião, Muralha, Riposte e o BackSlot. [Plano](docs/atualizacoes/v0.2.0_Duplas_e_Trocas_Rapidas.md)
- **0.1.0 — Base:** movimentação, armas, encantamentos, combos, finishers e parry. [Design](docs/DESIGN.md)
