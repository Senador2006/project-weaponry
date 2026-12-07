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
