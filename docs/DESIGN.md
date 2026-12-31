# Project Weaponry — Documento de Design

> Mod para Minecraft (NeoForge 26.2) que deixa o PvP e o PvE mais dinâmicos com novas mecânicas de armas, movimentação, encantamentos, combos e finishers — **simples de entender, divertido de dominar**.

**Status:** rascunho v0.9 (mod 1.3.0: Trims for the Win; ver [CHANGELOG](../CHANGELOG.md)) · **Mod ID proposto:** `betterpvp`

Convenções deste documento:
- **Definido** = veio da ideia original ou foi decidido na revisão.
- *Proposta* = número ou regra que eu preenchi para o design ficar completo. Todo número marcado como proposta deve ir para o arquivo de config, para ser ajustado nos testes.
- `20 ticks = 1 segundo`.

---

## Índice

1. [Pilares do design](#1-pilares-do-design)
2. [Controles](#2-controles)
3. [Armas](#3-armas)
4. [Movimentação](#4-movimentação)
5. [Encantamentos](#5-encantamentos)
6. [Sistema de Combos](#6-sistema-de-combos)
7. [Finishers](#7-finishers)
8. [Interface (HUD)](#8-interface-hud)
9. [Configuração](#9-configuração)
10. [Notas técnicas](#10-notas-técnicas)
11. [Decisões e pontos em aberto](#11-decisões-e-pontos-em-aberto)

---

## 1. Pilares do design

1. **Simples:** cada arma ganha **uma** ação nova e **um** combo. Nada de árvore de habilidades ou menus.
2. **Divertido:** as mecânicas criam jogadas (puxar inimigo com o tridente, se lançar com o mace, deslizar por baixo de um golpe, finalizar com estilo).
3. **Justo no PvP:** tudo tem cooldown ou custo, e todo efeito forte é validado no servidor.
4. **Funciona no PvE também:** combos e finishers valem em mobs, não só em jogadores.

---

## 2. Controles

| Ação | Tecla padrão | Contexto | Status |
|---|---|---|---|
| Estocada (Stab) | Botão direito | Espada na mão principal, **sem** escudo na secundária | Definido |
| Estocada (Stab) com escudo | `Shift` + botão direito | Espada na principal + escudo na secundária | Definido |
| Lançar Mace | Botão direito | Mace na mão principal | Definido |
| Heavy Attack | **Segurar** `G` e soltar | Machado na mão principal | Definido (tecla dedicada; `G` é *proposta*) |
| Dash | `R` | Qualquer momento | *Proposta* |
| Double Jump | `Espaço` no ar | No ar | *Proposta* |
| Slide | `Shift` enquanto corre | No chão, correndo | *Proposta* |
| Mergulho do Mace (perk) | `Shift` no ar | Perk do combo de Mace ativo | Definido |
| Finisher | Botão esquerdo (ataque) | Alvo marcado para finisher (§7) | Definido |
| Arremessar gadget | `Z` | Bolsa de Combate na barra ou na outra mão (§3.11) | Definido *(1.1.0)* |
| Próximo gadget | `H` | Bolsa de Combate na barra ou na outra mão | Definido *(1.1.0)* |
| Habilidade do trim | `Y` | Conjunto completo: 4 peças com o mesmo padrão de trim (§3.13) | Definido *(1.3.0)* |

Todas as teclas próprias do mod (Heavy Attack, Dash, Slide, gadgets, trim) aparecem em **Opções → Controles** e podem ser trocadas.

---

## 3. Armas

### 3.1 Espada — Estocada (Stab)

**Definido:** ao apertar o botão direito com uma espada, o jogador dá uma estocada simples para frente.

**Definido — escudo:** com escudo na mão secundária, o botão direito continua **bloqueando** (vanilla) e a estocada passa a ser `Shift` + botão direito.

*Proposta de funcionamento:*
- Golpe reto e estreito: acerta **só o primeiro alvo** na linha da mira (sem dano em área, sem Sweeping Edge).
- Alcance: **+1 bloco** em relação ao ataque normal.
- Dano: **100% do dano da espada** (igual a um golpe com a barra cheia) e a mesma repulsão de um ataque correndo, sem depender da barra de recarga do ataque. *(ajustado na revisão de 18/11)*
- Cooldown próprio: **1 s** (20 ticks).
- Encantamentos da espada (Afiação, Aspecto Flamejante etc.) se aplicam normalmente.

### 3.2 Espada — Dual Wielding

**Definido:** dá para segurar uma espada na mão principal e outra na mão secundária. Isso aumenta a velocidade de ataque.

*Proposta de funcionamento:*
- Ativa automaticamente quando **as duas mãos têm espada**.
- O botão esquerdo **alterna as mãos** a cada golpe (direita, esquerda, direita…), com animação de cada braço.
- Velocidade de ataque: **+25%**.
- Cada golpe usa o dano, os encantamentos e a durabilidade **da espada daquela mão**.
- O botão direito continua sendo a Estocada da mão principal.
- Ao segurar duas espadas, o combo usado é o de **Dual Wielding**, não o de Espada (ver §6).

### 3.3 Mace — Corrente

**Definido:** ao apertar o botão direito, o mace é lançado preso por uma corrente. Quando atinge uma superfície ou um mob, causa um impacto que empurra **qualquer entidade por perto, incluindo o próprio jogador**. Depois o mace volta para a mão.

*Proposta de funcionamento:*
- Alcance base da corrente: **8 blocos** (aumenta com o encantamento Chain).
- O mace viaja em linha reta e rápida; se chegar ao fim da corrente sem acertar nada, volta **sem** impacto.
- **Acerto direto em entidade:** dano igual ao dano base do mace (sem bônus de queda).
- **Onda de impacto:** raio de **3 blocos**, empurra todas as entidades para longe do ponto de impacto. Sem dano (só empurrão).
- O empurrão no próprio jogador permite usar o mace como **ferramenta de mobilidade** (lançar contra o chão para se impulsionar).
- O item fica "travado" na mão enquanto está lançado: some da mão, não ataca e não é lançado de novo. *Implementado:* trocar de slot recolhe a corrente na hora (o mace volta e a recarga começa).
- Cooldown após o retorno: **2 s**.
- Sinergia: *Wind Burst* aumenta a força do empurrão da onda de impacto.

### 3.4 Machado — Heavy Attack

**Definido:** segurando uma **tecla dedicada** (padrão `G`), o machado carrega um ataque pesado que causa mais dano se acertar.

*Proposta de funcionamento:*
- Segurar a tecla carrega; **soltar** desfere o golpe. O botão direito continua com a função vanilla (descascar troncos etc.).
- Tempo de carga completa: **1,5 s** (30 ticks). Enquanto carrega, o jogador anda devagar (igual a puxar o arco).
- Dano: **×1,6** com metade da carga até **×2,0** com carga completa, sempre acima de um crítico (×1,5); o heavy attack nunca soma com crítico. Empurrão extra na carga completa. *(ajustado na revisão de 18/11)*
- Soltar antes de 50% da carga cancela o golpe sem dano.
- Errar o golpe gasta a carga (precisa carregar de novo).
- Continua desativando escudos como no vanilla.

### 3.5 Adaga *(v0.3.0)*

Item próprio do mod, em 7 tiers (madeira a diamante na bancada: **1 material em cima de 1 graveto**; netherite na mesa de ferraria). Tag `betterpvp:daggers`. Segurada em **pegada invertida** (reversed grip): a lâmina sai pelo lado do dedo mínimo.

| | Ferro | Outros tiers |
|---|---|---|
| Dano | **4** | madeira/ouro 2 · pedra/cobre 3 · diamante 5 · netherite 6 |
| Velocidade | **2,4** golpes/s (9,6 de dano/s, igual à espada) | igual |
| Alcance | **2,5** blocos | igual |
| i-frames | o alvo fica imune só **6 ticks** depois de um golpe (vanilla: 10), senão a velocidade perderia o dano | igual |

- **Furtividade** (ação): agachado, sem correr e com a adaga por **3 s** → invisível de verdade para os outros jogadores (corpo, armadura, itens, nome, sombra) e para os mobs (perdem o alvo e não miram de novo). Acaba ao atacar, soltar o `Shift`, levar dano, trocar de item ou correr, e depois de **15 s**; aí **RT de 10 s**. Contra-jogo: partículas leves e o som dos passos ao andar, o Brilho revela, a hitbox continua no lugar. Agachar correndo continua sendo o Slide.
- **Emboscada:** o ataque (ou estocada, uppercut, Soco Pesado) que tira da invisibilidade é sempre crítico (×1,5).
- **Teste "nas costas":** cone de **120°** atrás do alvo, pela rotação do **corpo** (virar só a câmera não protege).
- Encantamentos: Backstabbing e Silencioso (§5).

### 3.6 Foice *(v0.3.0)*

7 tiers (**3 materiais em cima, graveto no meio e outro na diagonal de baixo**; netherite na ferraria). Tag `betterpvp:scythes`. Segurada como o mace (pela base do cabo).

| | Ferro | Outros tiers |
|---|---|---|
| Dano | **7,5** | madeira/ouro 5,5 · pedra/cobre 6,5 · diamante 8,5 · netherite 9,5 |
| Velocidade | **1,2** golpes/s (9,0 de dano/s) | igual |
| Alcance | **3,5** blocos | igual |

- **Varredura** como a da espada (Varredura funciona nela), num arco maior: pega até **2 blocos** para cada lado do alvo (espada: 1), sempre dentro do alcance.
- **Uppercut** (botão direito): **110%** de um golpe cheio e joga o alvo **~2 blocos** para cima. Cooldown **3 s**. Contra um escudo erguido: o escudo segura o dano, mas a foice o puxa para baixo e ele não sobe por **1 s**. Com escudo na secundária, o botão direito bloqueia e `Shift` + botão direito dá o uppercut.
- Encantamento Uppercut (§5).

### 3.7 Luva *(v0.3.0)*

7 tiers (**2 couros + 1 material**, sem forma; netherite na ferraria). Tag `betterpvp:gloves`. **Um item para o par:** com a luva na principal e a secundária vazia, ela aparece nos **dois punhos** (um modelo 3D em volta do punho) e o botão esquerdo **alterna os braços**; todo soco usa os números da luva.

| | Ferro | Outros tiers |
|---|---|---|
| Dano | **3** | madeira/ouro 1 · pedra/cobre 2 · diamante 4 · netherite 5 |
| Velocidade | **3,0** golpes/s (9,0 de dano/s) | igual |
| Alcance | **2,5** blocos | igual |
| i-frames | **5 ticks** (vanilla: 10) | igual |

- **Soco Pesado** (botão direito): **250%** de um soco cheio com repulsão forte. Cooldown **2 s**. Com escudo, botão direito bloqueia e `Shift` + botão direito soca. Durante o perk da Barragem a repulsão cai para **25%**, para o alvo não sair de perto da barragem.
- Com escudo na secundária, só a mão direita soca (dupla Brigão, §3.9).
- Encantamento Boxing (§5).

### 3.8 Sangramento e Bandagem *(v0.3.0)*

- **Sangramento** (`betterpvp:bleeding`): **1 de dano a cada 30 ticks por 10 s** (~6,5 no total). Ignora armadura, Proteção, escudo e os i-frames do alvo (sem mexer neles); a Resistência ainda reduz. Não acumula: aplicar de novo só renova o tempo. O leite e a Bandagem curam. Quem causou leva o crédito da morte. Vem do perk da Foice e das Gêmeas.
- **Bandagem:** papel + lã → 2. Segurar o botão direito **0,8 s parado** (uso rápido; andar cancela) tira o Sangramento e cura **2 corações**.
- Opção do cliente **`showBlood`**: desliga as partículas de sangue (Sangramento e finishers).

### 3.9 Duplas e troca da v0.3.0

As regras gerais das duplas e das trocas estão no documento da [v0.2.0](atualizacoes/v0.2.0_Duplas_e_Trocas_Rapidas.md). Detalhes de cada uma na [v0.3.0](atualizacoes/v0.3.0_Armas_Novas.md).

| Dupla | Montagem | Sinergia | Combo | Perk | Duração | RT |
|---|---|---|---|---|---|---|
| **Main-gauche** | Espada + adaga | A adaga na secundária carrega a furtividade e dá o Backstabbing aos golpes nas costas. **Finta:** espada com carga ≥ 90% expõe o alvo por 1,5 s; a estocada nele conta como nas costas e passa pelo escudo | 4 Fintas, não interrompível | **Passo das Sombras:** cada Finta deixa invisível por 2 s | 10 s | 45 s |
| **Gêmeas** | Adaga + adaga | Alterna as mãos; a furtividade carrega em 2 s | 5 golpes nas costas, interrompível | Golpes nas costas aplicam Sangramento | 10 s | 45 s |
| **Brigão** | Luva + escudo | Bloquear um golpe zera a recarga do Soco Pesado | 5 Socos Pesados até 2 s depois de um bloqueio, interrompível | O Soco Pesado afasta o escudo erguido (o golpe passa) e o deixa abaixado por 3 s | 10 s | 40 s |
| **Gladiador** *(era a troca Arpão)* | Espada + tridente na secundária | O botão direito arremessa o tridente (`Shift` + botão direito = estocada), que volta para a mão secundária. **Arpão:** quando o Pull dele puxa um alvo, o golpe de espada nele em até 1,5 s **atordoa 0,75 s** e é crítico; recarga de 5 s | 3 Arpões, não interrompível (janela 15 s) | **Maré:** o tridente volta para a mão na hora do puxão e o Arpão não recarrega | 10 s | 40 s |

| Troca | Abertura | Janela | Efeito | RT |
|---|---|---|---|---|
| **Ceifa** (foice → adaga) | Um uppercut que acerta | 12 ticks | O escudo do alvo cai e o golpe de adaga conta como **nas costas** (Backstabbing, Golpe Mortal, Gêmeas) | 10 s |

**Mobs:** a adaga, a foice e a luva entram nas listas de armas corpo a corpo dos mobs (zumbis, piglins, esqueletos wither, vindicadores), do mesmo material e com o mesmo peso de cada arma vanilla, sem tirar nenhuma (`weapons.mobSpawnWeapons`).

Main-gauche, Gladiador e Gêmeas usam o finisher da arma da mão principal (espada / espada / adaga); o Brigão, o da luva.

**Ajustes nas trocas da v0.2.0** (feitos na 0.3.0):

- **Âncora** (mace → lança) **removida**: o cooldown do vanilla não deixava firmar a lança a tempo.
- **Meteoro** (lança → mace) ganhou a variante da **investida**: uma investida da lança que acerta também abre a janela e vale **3 blocos** de queda (o lunge continua valendo 1,5 + 1,25 × nível, máx. 4). O golpe do mace ignora os i-frames da investida.
- **Ruptura** (espada → mace) só fecha com um mace com **Ruptura (Breach)**; os 30% de armadura ignorada somam aos do encantamento.
- **Arpão** (tridente → espada) virou a dupla **Gladiador** (acima).

### 3.10 Armas especiais e Coroa *(v0.4.0)*

Detalhes, decisões e testes no documento da [v0.4.0](atualizacoes/v0.4.0_Armas_Especiais.md).

Cada item especial é feito num **ritual** no **seu altar**: segurando o catalisador (os encantamentos que o resultado aceita passam), com as oferendas jogadas em cima do altar, **à noite** (o do Martelo do Trovão: **numa tempestade de raios**), pagando **5 corações**. Os altares não se fabricam nem quebram no survival; só existem na sua estrutura, rara e em biomas específicos. Com a mão vazia, o altar lista os seus rituais.

| Item | Altar (onde) | Catalisador | Números | Combo → Perk |
|---|---|---|---|---|
| **Tridente de Sangue** | Sangue (fundo dos oceanos profundos) | Tridente | 10 corpo a corpo, 10 arremessado, 500 de durabilidade | **Sangria** (3, interrompível) → o próximo acerto rouba 3 corações máximos por 30 s e faz sangrar |
| **Ceifadora** | Ceifador (Escuridão Profunda, y −45 a −25) | Foice de netherite | 10, 1,2/s, alcance 3,5, 2200; uppercut com Sangramento, recarga 6 s | **Juízo** (3, interrompível) → o próximo uppercut lança o **Corte Ceifador** (12 blocos, atravessa, rouba os buffs e inverte em debuffs) |
| **Lâmina do Abismo** | Abismo (Deltas de Basalto, y 34) | Espada de netherite | 13, 0,7/s, alcance 3,5, 2500, −10% de velocidade; duas mãos; varredura de 180° com dano cheio; guarda (60% de frente, 100% de flechas); +50% de dano com pouca vida; `G` = **Giro** (360°, 4 blocos) | **Massacre** (4, não interrompível) → **Fúria** 10 s (+30% de dano, sem repulsão, 15% de roubo de vida), depois a Exaustão |
| **Rompe-Terra** | Terra (montanhas) | Machado de netherite | 12, 0,8/s, 2500, −15% de velocidade, Dash com o dobro do cooldown; duas mãos; ignora 25% da armadura; desativa escudos como machado; `G` = **Terremoto** (3 blocos, joga todos para cima; carga cheia desativa os escudos da área) | **Tremor** (3, o Terremoto conta 2, não interrompível) → **Abalo**: o próximo Terremoto vai a 6 blocos e atordoa |
| **Martelo do Trovão** | Trovão (Colinas Ventosas), **só na tempestade** | Mace | 8, 0,6/s, 2200; golpe de queda do mace; botão direito = **Raio** (24 blocos, 8 de dano através da armadura, sem nenhum debuff, recarga 4 s) | **Tempestade** (5, não interrompível) → **Ira do Trovão**: o próximo Raio carrega 1 s e solta 8 raios que seguem o alvo (5 cada, através da armadura e dos i-frames, e em quem estiver a 2 blocos) |
| **Besta Sônica** | Eco (Cavernas de Gotejamento, subsolo) | Besta | 1200; a cada 20 s o disparo é uma **onda sônica** (20 blocos, atravessa blocos, 8 de dano verdadeiro, empurra) | **Eco** (5, interrompível) → **Leque Sônico**: o próximo disparo solta 3 ondas em leque |
| **Alabarda do Dragão** | Dragão (Terras Altas do End), **leva o Ovo do Dragão** | Lança de netherite | 10, 1/s, 3000; firmar = **Carga do Dragão** (+100% de velocidade, Dash e Slide mais fortes, rastro de fogo, até 10 s, água apaga, recarga 5 s); o portador brilha; no chão nunca some e volta do vazio | **Revoada** (5 ataques, não interrompível) → **Asas do Dragão** 40 s: elytra por cima da armadura, voo que não perde velocidade, Dash voando dispara para frente; RT 60 s |
| **Coroa** | Real (Badlands) | Capacete de ouro | Na cabeça: 20 corações no total e Velocidade I permanente; tirar e pôr logo não cura. Desde a v1.4.0, protege como um capacete de netherite (3 de armadura, 3 de resistência, 0,1 contra recuo, 407 de durabilidade, conserta com netherite) e aceita os encantamentos de capacete; os do capacete de ouro continuam | — |

**Regras comuns:** nenhuma arma especial tem **finisher** nem entra em **trocas**; os itens especiais **sempre caem ao morrer**, mesmo com `keepInventory`; o servidor é **avisado** quando alguém faz um no altar e quando alguém mata quem carrega um ("Fulano tomou a Ceifadora de Ciclano"). Não são únicos no mundo, exceto na prática a Alabarda do Dragão (só existe 1 Ovo do Dragão por mundo).

### 3.11 Battle Gadgets *(1.1.0)*

Detalhes, decisões e testes no documento da [v1.1.0](atualizacoes/v1.1.0_Battle_Gadgets.md). Itens de apoio feitos com materiais vanilla, cada um com **uma jogada**. Os arremessáveis vão com o botão direito, como bola de neve. Os de efeito (as duas Bolsas, o Novelo, os Estilhaços e o Frasco de Mel) dividem uma **recarga de 1,5 s** (usar um escurece todos); os Dardos têm a sua. Chefes e mobs grandes não são presos nem cegados. Nada coloca ou quebra blocos.

| Gadget | Receita | Jogada |
|---|---|---|
| **Bússola do Altar** | — (só em baús) | Aponta para o altar do seu tipo mais próximo, sozinha no inventário |
| **Dardos de Sílex** | 2 sílex + graveto + pena → 4 | Arremesso rápido, ~2 de dano; pelas costas, Sangramento; pega-se de volta |
| **Novelo de Teia** | 4 linhas + bola de slime → 2 | **Enredado** 2 s (−70% de velocidade, sem pulo, Dash, Double Jump e Slide; um golpe solta); no chão, uma teia que prende o primeiro que pisar |
| **Bolsa de Tinta** | papel + linha + bolsa de tinta → 2 | Nuvem (raio 3,5, 6 s): cego dentro, mobs perdem o alvo; com a adaga, Furtividade na hora |
| **Bolsa de Tinta Brilhante** | papel + linha + bolsa de tinta brilhante → 2 | Brilho 8 s (raio 4), acaba com a Furtividade e a Invisibilidade, apaga a tinta |
| **Estilhaços de Espeleotema** | sílex + espeleotema pontudo → 4 | Campo 3 × 3 por 30 s: 1 de dano/s e lentidão; correndo ou de Slide, sangra; agachado passa |
| **Revestimentos de Lâmina** (Incendiário, Venenoso, Gélido, Serrilhado) | ingrediente de poção + frasco | Os próximos 5 golpes da arma põem fogo, veneno, lentidão com gelo ou Sangramento |
| **Frasco de Mel** | garrafa de mel + pólvora → 1 | Poça 3 × 3 por 8 s: quem está nela fica **Grudado** (−60% de velocidade, metade do pulo, sem Dash, Double Jump e Slide) até sair; um golpe **não** solta. No máximo 2 poças por jogador |
| **Pedra de Amolar** | arenito + sílex → 1 | Afia a arma da outra mão: **+1,5 de dano** nos próximos 10 golpes. Não é gasta: tem 16 usos, como uma ferramenta. Soma com o Revestimento |
| **Bolsa de Combate** | couro ×3 + linha + lingote de ferro → 1 | Guarda 3 pilhas de gadgets arremessáveis. Na barra ou na outra mão: `Z` arremessa o escolhido sem tirar a arma da mão, `H` escolhe o próximo. Enche como a trouxa vanilla |

**Combinações pensadas:** Novelo + Estilhaços (o dano dos estilhaços não solta o Enredado); Mel + Estilhaços (Grudado, sai devagar do campo); Tinta + adaga (sumir na nuvem); Tinta Brilhante contra as duas; Bolsa de Combate + qualquer arma (arremessar sem trocar de mão). A aba **Project Weaponry** do criativo tem todos os itens do mod.

### 3.12 Samurais e Ninjas *(1.2.0)*

Detalhes, decisões e testes no documento da [v1.2.0](atualizacoes/v1.2.0_Samurai_and_Ninjas.md). Todos os números ficam na config (`weapons.katana`, `weapons.staff`, `weapons.kunai`, `weapons.shuriken`, `weapons.atomic`, `gadgets.paper*`).

| Arma | Receita | Números (ferro) | Botão direito | Combo |
|---|---|---|---|---|
| **Katana** (7 tiers, tag `betterpvp:katanas`) | 2 materiais na diagonal + graveto; netherite na ferraria | 5 de dano, 2,0 golpes/s, 3 blocos | **Corte**: avança até 2 blocos e corta o primeiro alvo à frente (80% de um golpe cheio); recarga 12 ticks, e o alvo fica imune a ela nesse tempo. Não avança contra um escudo erguido | **Iaido** (5): o Corte recarrega na metade do tempo por 10 s |
| **Bastão** (7 tiers, tag `betterpvp:staffs`) | material + 2 bambus; netherite na ferraria | 4 de dano, 1,6 golpes/s, **4 blocos** | **Varrida**: acerta todos num arco de 120° à frente (70%) e empurra para longe, nunca para cima; recarga 16 ticks | **Dispersão** (5): a próxima Varrida empurra o dobro e derruba escudos erguidos por 2 s |
| **Kunai** | lingote de ferro + sílex + linha | 3 de dano, **5 cargas**, recarga 10 ticks | Arremessa (gasta uma carga). Atravessa o primeiro alvo e cai no chão; passar por cima devolve a carga | — |
| **Shuriken** | lingote de ferro + pepita de ferro | 2 de dano, **10 cargas**, recarga 6 ticks | Igual à kunai; aceita **Augment** (leque) | — |
| **Katana Atômica** (altar) | Ritual no Altar do Vento | 8 de dano, 1,6 golpes/s, 2200 de durabilidade | **Corte Duplo**: atravessa o alvo (até 3 blocos) e, 4 ticks depois, volta cortando de novo; sem acerto na ida, não há volta. Recarga 24 ticks | **Átomo** (5): a próxima volta que acerta abre um círculo de 5 blocos de raio por 5 s; o dono fica preso nele (sem Dash nem pérola), e quem mais estiver (ou entrar) lá dentro também: sair andando puxa de volta à borda, e só um empurrão (repulsão, explosão, golpe) liberta. Todos lá dentro levam cortes de 2 a cada 5 ticks (máx. 12 por alvo). Um empurrão que tira o dono acaba com ele |

- **Cargas:** a kunai e a shuriken não se gastam. Em 0, o item fica no slot (escurecido, com o número em vermelho) e não arremessa. O número de cargas aparece no ícone e na barra de durabilidade.
- **Papéis** (papel + pólvora / bolsa de tinta / Novelo de Teia → 2): com o papel numa mão e a kunai ou shuriken na outra, o botão direito enrola o papel na arma, por 3 arremessos. **Explosivo** (só kunai): estouro de raio 1,5 e 3 de dano no centro, sem quebrar blocos. **Tinta**: nuvem de tinta menor (raio 2, 3 s). **Teia**: o alvo atingido fica Enredado por 1 s.
- **Livro-guia:** `/projectweaponry guide` (qualquer jogador; não dá um segundo). O texto vem das traduções, então o guia se atualiza com o mod. `/betterpvp` continua funcionando nesta versão.
- **Torre do Vento** (selva de bambu): pagode de bambu de 4 andares com baús de papéis, kunais e shurikens; no terraço, o **Altar do Vento**, um baú com papéis explosivos e um livro de **Augment**, e um atril com o guia. A **Bússola do Vento** sai nos baús de templo da selva.
- **Ritual da Katana Atômica:** katana de netherite + estrela do Nether, 4 fragmentos de eco, 8 cargas de vento, 4 blocos de ametista, 8 pólvoras; 5 corações; à noite. Os encantamentos passam, menos o Slash.
- Katana na cintura aparece **embainhada** (slot das costas); o bastão vai nas costas, na diagonal.

### 3.13 Trims for the Win *(1.3.0)*

Cada **padrão de trim** vanilla ganha uma **habilidade ativa**, com cara de magia. Detalhes, decisões e testes no documento da [v1.3.0](atualizacoes/v1.3.0_Trims_for_the_Win.md). Todos os números ficam na config (seção `trims`).

- **Conjunto completo:** as 4 peças (capacete, peitoral, calças, botas) com o **mesmo padrão**. O material do trim não muda a força, só a cor do círculo mágico. Vale qualquer armadura que aceita trim; a Coroa não aceita.
- **Tecla `Y`:** o cliente pede, o servidor confere o conjunto, a recarga e o estado. Completar um conjunto exige **10 s de aquecimento** (o conjunto vestido ao entrar no mundo já vem pronto). Tirar uma peça acaba com a habilidade na hora.
- **Recarga por padrão**, guardada no jogador e mantida na morte; começa quando a habilidade **termina**. Sem alvo ou sem espaço (Parafuso, Pináculo, Moldador, Explorador), nada acontece e a recarga não é gasta.
- **Aliados:** nenhuma habilidade dá buff a outro jogador. O time do placar e os próprios bichos domados só servem para **não** serem acertados. **Chefes** (`#betterpvp:gadget_immune`) levam dano, mas não controle.
- **Nada quebra nem coloca bloco:** onda, torre, tornado e cúpula são entidades que somem sozinhas. A única mudança no mundo é a chuva da Maré.

| Nível | Recarga | Trim (onde) | Habilidade |
|---|---|---|---|
| **I — Comum** | 45 s | **Costa** (naufrágio) | Onda de 5 × 3 que anda 12 blocos: empurra e dá Lentidão III → II → I em 5 s |
| | | **Sentinela** (posto de saqueadores) | Brilho por 10 s nos inimigos a até 24 blocos; acaba com Furtividade e Invisibilidade; +20% de flecha em quem brilha |
| | | **Selvagem** (templo da selva) | 15 s: escala paredes, Salto II e Regeneração I |
| | | **Duna** (pirâmide) | Tempestade de raio 4 que anda junto por 8 s: Lentidão II e 1 de dano/s nos inimigos; projéteis perdem 70% da velocidade |
| **II — Incomum** | 60 s | **Vex** (mansão) | 6 vexes por 15 s *(4 até a 1.3.0)*, um ataque por segundo cada, no alvo do jogador; metade do dano em jogadores |
| | | **Olho** (fortaleza) | Laser de 10 s (4 de dano/s desde a 1.3.3, era 2; 16 blocos) que gasta 6 de durabilidade de cada peça por acerto; o jogador fica com Lentidão VI |
| | | **Explorador** (Ruínas de Trilha) | Teleporte de 8 blocos para onde olha, sem dano de queda; **2 cargas** |
| | | **Moldador** (Ruínas de Trilha) | Torre de terracota de 4 blocos por 12 s, que leva o jogador; ameias param projéteis de baixo; 40 de vida |
| | | **Ascendente** (Ruínas de Trilha) | Lança 10 blocos para cima com Queda Lenta; empurra quem está a 3 blocos |
| | | **Anfitrião** (Ruínas de Trilha) | Regeneração III por 6 s (~5 corações) |
| **III — Raro** | 90 s | **Maré** (Guardião Ancião) | Chuva por 40 s (se o céu estava limpo); Velocidade II na terra, Graça do Golfinho na água |
| | | **Focinho** (bastião) | Investida de 8 blocos: 6 de dano e joga para cima e para a frente; metade do dano recebido, sem repulsão |
| | | **Costela** (fortaleza do Nether) | 15 s: golpes dão Wither II por 4 s; imune a fogo e Wither |
| | | **Parafuso** (Trial Chambers) | Raio que pula entre até 4 inimigos, 4 de dano cada, o dobro em quem está molhado |
| | | **Fluxo** (cofre sinistro) | Tornado de raio 3 por 6 s onde o jogador mira: puxa, levanta, fere e devolve projéteis |
| **IV — Épico** | 120 s | **Proteção** (Cidade Ancestral) | Cúpula de raio 4 por 8 s: projéteis de fora não entram (40 de vida), Resistência III dentro *(IV até a 1.3.0)*, inimigos empurrados e lentos |
| | | **Pináculo** (Cidade do End) | 6 balas de shulker nos inimigos a até 16 blocos: 6 de dano e Levitação por 2 s cada |
| **V — Lendário** | 180 s | **Silêncio** (Cidade Ancestral) | 20 s de Força III, golpes ignoram 10% da armadura; Escuridão por 10 s nos inimigos a até 16 blocos e em quem leva golpe |

- **HUD:** o ícone do molde à esquerda da barra, com a recarga (ou o aquecimento) e, ativa, a duração; o Explorador mostra as cargas prontas. **Dica na armadura:** "Conjunto Costa (3/4) · Comum" e, com 4/4, a habilidade, a tecla e o que ela faz.
- **Livro-guia:** capítulo "Trims" (páginas 12 a 16), com os níveis e as combinações. Na 1.3.1 o item abre o **Códice** (§10.27); as páginas ficam para o atril.

#### Combinações *(1.3.1)*

Um padrão **e** um material certos em **cada** peça dão uma habilidade própria, usada com a mesma tecla e com recarga própria. A combinação vem **antes** do conjunto que ela também for (4 Silêncio de netherite é o Silêncio Absoluto); desligada na config, volta a valer o conjunto. Mais combinações virão. Config: `trims.combos`.

| Combinação | Capacete | Peitoral | Calça | Botas | Recarga | Habilidade |
|---|---|---|---|---|---|---|
| **Inferno** | Costela · redstone | Costela · redstone | Costela · ouro | Silêncio · ouro | 120 s | 20 s de Resistência II e Força II; todo golpe (corpo a corpo, flecha, besta, tridente) põe fogo no inimigo por 5 s |
| **Silêncio Absoluto** | Silêncio · netherite | Silêncio · netherite | Silêncio · netherite | Silêncio · netherite | 180 s | 10 s de invisibilidade total que atacar, apanhar ou trocar de item não quebra; Força II |
| **Tempestade** | Fluxo · lápis | Maré · lápis | Duna · lápis | Explorador · lápis | 120 s | 15 s de chuva num raio de 10 blocos que anda junto: 1 de dano/s nos inimigos, Correnteza fora d'água, um raio (+5) em cada inimigo acertado dentro |
| **Custos Legis** | Silêncio · ametista | Olho · ametista | Costela · ametista | Costela · ametista | 120 s | Só tag `CustosLegis` ou operador: jogadores a até 24 blocos recebem Fraqueza por 30 s, 1 nível a cada 10 de karma |
| **Nevasca** *(1.3.2)* | Ala · diamante | Costa · diamante | Ala · diamante | Costa · diamante | 150 s | 10 s: inimigos a até 8 blocos congelam como na neve fina (mais lentos, depois 1 de dano a cada 2 s); a água sob o jogador vira gelo |
| **Canhão Orbital** *(1.3.2)* | Torre · ametista | Moldador · ametista | Elevador · ametista | Sentinela · ametista | 300 s | Dá a Vara Orbital por 20 s *(1.4.0)*: o ataque cai onde o anzol for puxado (até 40 blocos); 2 s depois caem 64 TNT em anéis concêntricos num raio de 12 blocos, explodindo do centro para fora (quebram blocos, opção na config) |
| **Deus do Sangue** *(1.3.2)* | Focinho · ouro | Costela · redstone | Costela · redstone | Focinho · ouro | 120 s | 20 s de Força II; tudo que for carregado na besta vira um fogo de artifício de 7 explosões (19 de dano em área) |
| **Guarda Perfeita** *(1.3.2, Swight)* | Ala · ferro | Sentinela · ferro | Ala · ferro | Sentinela · ferro | 120 s | 10 s: o escudo bloqueia de todos os lados, sem atraso, e machado não o desativa; cada bloqueio empurra o atacante e dá absorção (até 4 corações) |
| **Um Contra Cem** *(1.3.2, Flowtives)* | Fluxo · ametista | Fluxo · ametista | Fluxo · ametista | Fluxo · ametista | 120 s | 12 s: um nível de Resistência e de Força a cada inimigo a até 8 blocos, até III *(1.3.3; era a cada 2)* |
| **Braço Direito** *(1.3.2, FerreMC)* | Anfitrião · ouro | Duna · ouro | Anfitrião · ouro | Duna · ouro | 120 s | 15 s ligado ao aliado do time mais perto: metade do dano dele vem para o jogador (Resistência II), que dá um impulso até ele quando ele apanha |
| **Piada Mortal** *(1.3.2, ClownPierce)* | Vex · redstone | Selvagem · ouro | Vex · lápis | Selvagem · redstone | 120 s | 4 s de invisibilidade total e 3 cópias correndo; quem bate numa cópia fica cego e perde meio coração para o jogador |
| **Horse Gambler** *(1.3.3)* | Maré · ouro | Vex · ouro | Fluxo · ouro | Costa · ouro | 120 s | Corrida de 4 cavalos armada: o jogador escolhe o vencedor e o último, os jogadores a até 10 blocos apostam. Quem acerta monta junto (Velocidade III, lança com Afiação V) e duela com o jogador; quem erra fica com Lentidão I e Fraqueza I por 15 s, e quem apostou no último com Lentidão III, Fraqueza II e Escuridão. O vencedor do duelo zera a recarga, ganha +1 de Velocidade e mais 15 s |
| **Copycat** *(1.3.3)* | Elevador · ferro | Silêncio · diamante | Sentinela · redstone | Costa · ouro | 90 s | Usa o que a última vítima tinha: a habilidade de trim do jogador (sem trim, os efeitos bons dele) ou o poder do mob (creeper, enderman, blaze, ghast, wither, esqueletos, afogado, warden, evocador, devastador, golem de ferro, shulker, guardiões, breeze, esqueleto wither, slimes, phantom, zumbis, brutos, bruxa; aranha e vex emprestam a Selvagem e o Vex) |
| **Olho do Tempo** *(1.3.2)* | Explorador · esmeralda | Olho · esmeralda | Parafuso · esmeralda | Maré · esmeralda | 150 s | 6 s aparando todo ataque de alguém (golpe, projétil, explosão, magia); jogadores e mobs hostis a até 10 blocos ficam em Câmera Lenta (o tempo deles a 40%); o jogador fica com Fraqueza I |

- **Karma:** criaturas inofensivas (mob que não é monstro, menos o boneco de treino) e jogadores mortos no **período** atual de 10 dias do Minecraft. Os períodos começam nos dias múltiplos de 10, iguais para todos, e a contagem zera em cada um. Ninguém vê o número.
- **Teste:** `/projectweaponry killfeed <alvos> [mortes]` (OP) dá um karma a jogadores ou manequins (ou mostra o deles). O Custos Legis também julga os manequins por perto, e eles mostram o veredito.

---

## 4. Movimentação

Todas as habilidades de movimento funcionam sem encantamento; os encantamentos de armadura só as melhoram.

**Bloqueios *(1.1.0)*:** Dash, Double Jump e Slide não saem enquanto o jogador está **Enredado** (Novelo de Teia), **Grudado** (Frasco de Mel) ou **Atordoado** (Quebra-Guarda, Arpão, Abalo; `movement.stunBlocksMovement`, ligado por padrão).

### 4.1 Dash

**Definido:** um pequeno dash para frente.

*Proposta:*
- Impulso na direção em que o jogador está andando (ou para frente se estiver parado).
- Distância: **~4 blocos**.
- Funciona no chão e no ar (uma vez por pulo no ar).
- Cooldown: **3 s**. Gasta um pouco de fome (exaustão `0.5`).

### 4.2 Double Jump

**Definido:** um segundo pulo que também **anula o momentum**.

*Proposta:*
- Apertar pulo no ar dá um segundo pulo, uma vez antes de tocar o chão.
- Zera a velocidade vertical (e a distância de queda acumulada) antes de aplicar o pulo — ou seja, salva de quedas se usado a tempo.
- Altura: igual a um pulo normal (~1,25 bloco).
- Recarrega ao tocar o chão.
- Efeito colateral intencional: zerar a queda também **zera o bônus de dano do mace**, então não é um exploit.

### 4.3 Slide

**Definido:** um deslize que ajuda a passar por lugares estreitos.

*Proposta:*
- Agachar enquanto corre no chão inicia o slide.
- A hitbox abaixa para **0,6 bloco** de altura (igual a nadar/rastejar), permitindo passar por buracos de 1 bloco.
- Duração: **0,75 s**, com velocidade um pouco maior que a corrida, desacelerando no fim.
- Se terminar embaixo de um teto de 1 bloco, o jogador continua rastejando até sair.
- Cooldown: **1,5 s**.

---

## 5. Encantamentos

### 5.1 Resumo

| Encantamento | Item | Nível máx. | Efeito (resumo) | Onde obter |
|---|---|---|---|---|
| Dual Blade | Espada | III | + velocidade de ataque (só em Dual Wielding) | Mesa, aldeões |
| Reach | Espada | II | + alcance de ataque | Mesa, aldeões |
| Stab | Espada | III | + dano da estocada (pouco) | Mesa, aldeões |
| Heavy Slash | Machado | III | + dano do Heavy Attack | Mesa, aldeões |
| Chain | Mace | III | + tamanho da corrente | **Trial Chambers** |
| Pull | Tridente | I | Puxa o inimigo atingido (só com Lealdade) | **Ruínas oceânicas** |
| Fast Pull | Arco | III | Puxa o arco mais rápido | Mesa, aldeões |
| Grappling Hook | Besta | I | Leva o jogador até onde a flecha acertou | **Postos de saqueadores** |
| Double Arrow | Besta | I | Atira duas flechas seguidas | **Postos de saqueadores** |
| Wall | Escudo | III | Empurra quem bater no escudo | Aldeões (o escudo não vai na mesa no vanilla) |
| Disable | Escudo | III | Escudo volta mais rápido depois de desativado | Aldeões (o escudo não vai na mesa no vanilla) |
| Double Jump | Botas | II | + altura do double jump | Mesa, aldeões |
| Dash | Botas | II | + distância do dash | Mesa, aldeões |
| Slide | Calças | III | + duração do slide e lança mobs para cima | Mesa, aldeões |
| Backstabbing *(v0.3.0)* | Adaga | III | +15% de dano por nível em golpes nas costas | **Cidades Antigas** |
| Silencioso *(v0.3.0)* | Botas | I | Os passos não fazem som (andando, correndo e na furtividade) | **Cidades Antigas** |
| Uppercut *(v0.3.0)* | Foice | III | +15% de dano e +0,3 bloco de altura por nível no uppercut | Mesa, aldeões |
| Boxing *(v0.3.0)* | Luva | III | +0,5 de dano por nível em todo soco | Mesa, aldeões |
| Slash *(1.2.0)* | Katana | III | O Corte avança +0,25 bloco e bate +15% por nível | Mesa, aldeões |
| Posture *(1.2.0)* | Bastão | III | A Varrida bate +15% e empurra +10% por nível | Mesa, aldeões |
| Augment *(1.2.0)* | Shuriken | V | +1 shuriken por nível, em leque de 8°; o mesmo alvo leva no máximo 3 de um arremesso | **Torre do Vento** (terraço) |

### 5.2 Obtenção

**Definido:**
- **Encantamentos de estrutura** (exclusivos, *não* aparecem na mesa nem com aldeões):
  - Besta (Grappling Hook, Double Arrow) → baús de **Postos de saqueadores** (Pillager Outposts).
  - Tridente (Pull) → baús de **Ruínas oceânicas** (Ocean Ruins).
  - Mace (Chain) → recompensas das **Trial Chambers** (baús e cofres).
- **Drops raros** *(1.3.3, `rareDrops` na config)*: o cofre das Trial Chambers tem 5% de chance de um Núcleo Pesado a mais (o sinistro, 20%); o afogado morto por jogador solta o tridente que segura em 50% das vezes (vanilla 8,5%) e os outros soltam um tridente gasto em 5%.
  - Adaga (Backstabbing) e botas (Silencioso) → baús das **Cidades Antigas** *(v0.3.0)*.
- **Os demais** aparecem na **mesa de encantamento** e no comércio com **bibliotecários (aldeões)**.

*Proposta:* chance de ~15% por baú para um livro de estrutura (configurável), com o nível sorteado entre os possíveis.

### 5.3 Detalhes

#### Espada

**Dual Blade (I–III)** — aumenta a velocidade de ataque. **Só funciona em Dual Wielding** (definido).
- *Proposta:* **+10% por nível**.

**Reach (I–II)** — aumenta a distância de ataque.
- *Proposta:* **+0,5 bloco por nível** contra entidades (não afeta alcance de blocos).

**Stab (I–III)** — aumenta um pouco o dano da estocada.
- *Proposta:* **+0,5 de dano por nível** (máx. +1,5 = menos de 1 coração).

#### Machado

**Heavy Slash (I–III)** — aumenta o dano do Heavy Attack.
- *Proposta:* multiplicador da carga completa sobe **+0,15 por nível** (×2,15 / ×2,30 / ×2,45).

#### Mace

**Chain (I–III)** — aumenta o tamanho da corrente.
- *Proposta:* **+3 blocos por nível** (11 / 14 / 17 blocos).

#### Tridente

**Pull (I)** — ao acertar um inimigo, puxa ele. **Só funciona com Lealdade.**
- *Proposta:* quando o tridente volta (Lealdade), arrasta o alvo atingido junto em direção ao jogador, com força suficiente para trazê-lo ~70% do caminho.
- Incompatível com Correnteza (Riptide) — já é incompatível com Lealdade no vanilla.

#### Arco

**Fast Pull (I–III)** — puxa o arco mais rápido (diminui o *tempo* de puxada).
- *Proposta:* tempo para carga total cai **15% por nível** (vanilla 1 s → 0,85 / 0,70 / 0,55 s).

#### Besta

**Grappling Hook (I)** — ao atirar, o jogador é levado até onde a flecha acertou. Se houver blocos no caminho, ele para.
- **Definido:** só puxa quando a flecha acerta **um bloco**. Acertar uma entidade funciona como flecha normal.
- *Proposta:*
  - O jogador é puxado em linha reta; ao bater em um bloco no caminho, para ali.
  - A flecha volta para o inventário (não é perdida).
  - A distância de queda é zerada ao chegar.
- Incompatível com **Double Arrow**, **Multishot** e **Piercing**.

**Double Arrow (I)** — atira duas flechas, uma seguida da outra.
- **Definido:** consome **duas flechas** (uma por projétil).
- *Proposta:* a segunda flecha sai **4 ticks** (0,2 s) depois da primeira.
- Incompatível com **Grappling Hook** e **Multishot**.

#### Escudo

**Wall (I–III)** — quando o escudo é atingido, empurra o inimigo.
- *Proposta:* só contra ataques **corpo a corpo** bloqueados. Empurrão de força 0,5 / 0,8 / 1,1.

**Disable (I–III)** — o escudo volta mais rápido depois de ser desativado (por um machado, por exemplo).
- *Proposta:* **−25% por nível** no tempo de desativação (vanilla 5 s → 3,75 / 2,5 / 1,25 s).

#### Armadura

**Double Jump (Botas, I–II)** — aumenta a altura do double jump.
- *Proposta:* **+25% por nível**.

**Dash (Botas, I–II)** — aumenta a distância do dash.
- *Proposta:* **+1,5 bloco por nível** (5,5 / 7 blocos).

**Slide (Calças, I–III)** — aumenta o tempo de slide; se acertar um mob na frente, ele é lançado para cima.
- *Proposta:* **+0,25 s por nível**. Mob atingido é lançado com força 0,4 / 0,6 / 0,8 para cima. Acontece uma vez por mob por slide.

---

## 6. Sistema de Combos

### 6.1 Regras gerais

- Cada arma tem um **contador de combo** (ex.: `3/5`). Cada acerto válido soma 1.
- Ao completar o contador, o **Perk** (bônus) é ativado por um tempo.
- Quando o perk **termina**, o combo entra em **Reload Time (RT)**: o contador fica bloqueado até o tempo acabar (definido). Ex.: Espada = 10 s de perk + 30 s de RT.
- Os combos contam acertos tanto em **jogadores quanto em mobs**.
- Cada arma tem seu contador separado. Trocar de arma **não** zera o contador das outras.

**Tipos de combo:**

| Tipo | O que zera o contador |
|---|---|
| **Interrompível** | Levar dano, errar um golpe/flecha, ou ficar mais de **3 s** sem acertar *(proposta)* |
| **Não interrompível** | Só ficar tempo demais sem acertar (janela maior — ver tabela) |

### 6.2 Tabela de combos

| Arma | Acertos | Tipo | Perk | Duração | RT (após o perk) |
|---|---|---|---|---|---|
| Espada | 5 | Interrompível | Todo golpe é crítico | 10 s | 30 s |
| Dual Wielding | 7 | Interrompível | Velocidade de ataque "estilo 1.8" | 5 s | 60 s |
| Mace | 3 | Não interrompível (janela 6 s*) | Mergulho com `Shift` no ar | 20 s | 40 s |
| Machado | 3 Heavy Attacks | Não interrompível (janela 8 s*) | Carga do Heavy Attack pela metade | 10 s | 30 s |
| Arco — CartPvP | 3 flechas em carrinho de TNT | Não interrompível (janela 15 s*) | Próxima explosão: ×2 no inimigo, ×0,5 em você | Até a próxima explosão (máx. 30 s*) | 40 s |
| Arco — Normal | 7 flechas em inimigos | Interrompível | Flechas com dano ×2 | 15 s | 40 s |
| Besta | 10 | Interrompível | Flechas teleguiadas (acerto garantido) | 3 disparos | 45 s |
| Tridente | 5 Pulls | Não interrompível (janela 10 s*) | Próximo Pull trava o inimigo no ar | 2 s de trava | 45 s |
| Adaga — Golpe Mortal *(v0.3.0)* | 3 golpes nas costas | Não interrompível (janela 10 s) | O próximo golpe de adaga tira 50% da vida **atual** (33% pela frente) | 15 s (o golpe é um só) | 45 s |
| Foice — Colheita *(v0.3.0)* | 5 (uppercuts contam) | Interrompível | O próximo golpe aplica Sangramento | Até o golpe (máx. 10 s) | 30 s |
| Luva — Barragem *(v0.3.0)* | 7 (Soco Pesado conta) | Interrompível | O próximo soco solta 8 socos em 1 s | Até o soco (máx. 10 s) | 40 s |
| Tridente de Sangue — Sangria *(v0.4.0)* | 3 (golpes e arremessos) | Interrompível (errar o arremesso também zera) | O próximo acerto rouba 3 corações máximos por 30 s e faz sangrar | Até o acerto (máx. 15 s) | 45 s |
| Ceifadora — Juízo *(v0.4.0)* | 3 (uppercuts contam) | Interrompível | O próximo uppercut lança o Corte Ceifador | Até o uppercut (máx. 15 s) | 45 s |
| Lâmina do Abismo — Massacre *(v0.4.0)* | 4 golpes (o Giro conta 2) | Não interrompível (janela 8 s) | Fúria: +30% de dano, sem repulsão, 15% de roubo de vida | 10 s | 60 s |
| Rompe-Terra — Tremor *(v0.4.0)* | 3 (o Terremoto conta 2) | Não interrompível (janela 10 s) | Abalo: o próximo Terremoto vai duas vezes mais longe e atordoa | Até o Terremoto (máx. 15 s) | 45 s |
| Martelo do Trovão — Tempestade *(v0.4.0)* | 5 (golpes e Raios) | Não interrompível (janela 10 s) | Ira do Trovão: o próximo Raio vira uma barragem de 8 raios que segue o alvo e atravessa armadura | Até o Raio (máx. 15 s) | 45 s |
| Besta Sônica — Eco *(v0.4.0)* | 5 (flechas e ondas) | Interrompível (errar a flecha também zera) | Leque Sônico: o próximo disparo solta 3 ondas | Até o disparo (máx. 15 s) | 45 s |
| Alabarda do Dragão — Revoada *(v0.4.0)* | 5 ataques (estocadas e firmar) | Não interrompível (janela 15 s) | Asas do Dragão: elytra por cima da armadura, voo que segura a velocidade, Dash voando | 40 s | 60 s |
| Katana — Iaido *(1.2.0)* | 5 (golpes e Cortes) | Interrompível | O Corte recarrega na metade do tempo | 10 s | 45 s |
| Bastão — Dispersão *(1.2.0)* | 5 (golpes e Varridas) | Interrompível | A próxima Varrida empurra o dobro e derruba escudos | Até a Varrida (máx. 10 s) | 40 s |
| Katana Atômica — Átomo *(1.2.0)* | 5 (golpes e Cortes Duplos) | Interrompível | A próxima volta do Corte Duplo abre o círculo de cortes | Até o Corte Duplo (máx. 10 s) | 45 s |

\* = *proposta*.

### 6.3 Detalhes dos perks

**Espada — Auto Crit:** todo golpe conta como crítico (×1,5) sem precisar pular. *Proposta:* só vale com a barra de ataque cheia, para não virar spam.

**Dual Wielding — Estilo 1.8:** a barra de recarga do ataque some, dá para clicar sem penalidade. Os frames de invencibilidade do alvo (0,5 s) continuam valendo, então o dano por segundo tem limite natural.

**Mace — Mergulho:** com o perk ativo, apertar `Shift` no ar joga o jogador para baixo em alta velocidade. A velocidade do mergulho **conta** para o bônus de queda do mace, mas o jogador **não toma dano de queda** durante o perk. **Definido:** o dano por acerto tem um **teto configurável** (*proposta:* 20 de dano = 10 corações). Acertos com a corrente também contam para o combo *(proposta)*.

**Machado — Carga rápida:** Heavy Attack carrega na metade do tempo (1,5 s → 0,75 s).

**Arco CartPvP — Explosão amplificada:** a próxima explosão de carrinho de TNT causada pelo jogador dá dano ×2 nos inimigos e ×0,5 no próprio jogador.

**Arco Normal — Dano dobrado:** todas as flechas atiradas durante 15 s dão dano ×2.

**Besta — Acerto garantido:** os **próximos 3 disparos** fazem uma curva leve até o inimigo mais próximo da mira, desde que ele esteja dentro de um cone pequeno (~10°) e sem bloco no caminho.

**Adaga — Golpe Mortal:** o primeiro golpe de adaga no perk tira **50% da vida atual** do alvo nas costas (**33%** pela frente), ignorando armadura, Proteção e i-frames; por ser da vida atual, nunca mata sozinho. Mobs com mais de 100 de vida: teto de **20** de dano. O perk continua até o fim para o finisher poder sair.

**Foice — Colheita:** o primeiro golpe de foice que acerta depois do perk começar aplica o Sangramento (§3.8) e encerra o perk.

**Luva — Barragem:** o primeiro soco que acerta depois do perk começar solta **8 socos em 1 s**, cada um com **30%** do dano de um soco, passando pelos i-frames e com só **10%** da repulsão normal; o alvo fica com Lentidão IV durante a barragem. Com o perk ativo, o Soco Pesado empurra só **25%** do normal.

**Tridente — Trava no ar:** o próximo Pull levanta o inimigo e o deixa parado no ar por 2 s (sem gravidade, sem conseguir se mover). Exige o encantamento Pull.

### 6.4 Prioridade de combos

- Duas espadas nas mãos → combo de **Dual Wielding**. Uma espada → combo de **Espada**.
- Flechas que acertam carrinho de TNT contam para **CartPvP**; flechas que acertam entidades vivas contam para **Arco Normal**.
- *(v0.3.0)* Espada + adaga → **Main-gauche** (no lugar do combo da espada). Duas adagas → **Gêmeas** (no lugar do Golpe Mortal). Luva + escudo → **Brigão** (no lugar da Barragem). Espada + tridente na secundária → **Gladiador** (no lugar dos combos da espada e do tridente; os Pulls dele não contam para o tridente). Só os golpes de adaga **nas costas** contam para o Golpe Mortal e as Gêmeas.

---

## 7. Finishers

**Definido:** um finisher é um golpe especial **com animação** que fica disponível quando:
1. o **combo daquela arma está completo** (perk ativo), **e**
2. o alvo está com **menos de 20% da vida máxima** (configurável).

**Definido:**
- Quando as duas condições batem, o alvo ganha um **marcador** visual. O **próximo ataque normal** nele dispara o finisher automaticamente (sem tecla extra).
- O finisher **mata direto**, em mobs e em jogadores: causa dano igual à **vida restante do alvo**.
- **Totem da Imortalidade anula a finalização** (0.3.0): se o alvo segura um totem em qualquer mão quando a finalização ia começar, ela não acontece. O totem é gasto (efeitos e animação do vanilla, a vida fica como está) e o golpe que ia começar a cena é cancelado. Depois disso o alvo fica **3 s imune a finalizações** (`finisher.totemImmunityTicks`), mesmo abaixo de 20% da vida. A imunidade não protege contra dano. O comando `/betterpvp finisher` ignora o totem, porque serve só para ver a cena.

*Proposta de funcionamento:*
- Marcador: ícone acima da cabeça + brilho leve.
- Durante a animação (máx. **1,5 s**), atacante e alvo ficam presos no lugar; o atacante é **imune a dano** durante a animação, o alvo não pode agir.
- Usar o finisher **encerra o perk** do combo na hora (o RT começa).
- Chefes (Wither, Ender Dragon, Warden) não podem ser finalizados — *proposta*.

*Proposta de finisher por arma (curto e legível):*

| Arma | Animação do atacante | Reação do alvo |
|---|---|---|
| Espada | Estocada giratória + golpe de cima | Recua e cai |
| Dual Wielding | Sequência rápida de cortes em X | Gira e cai |
| Mace | Salto curto + pancada no chão | Esmagado (onda de impacto) |
| Machado | Golpe lateral pesado | Arremessado para trás |
| Arco | Tiro carregado à queima-roupa | Empurrado para longe |
| Besta | Disparo duplo no peito | Cai de joelhos |
| Tridente | Puxa o alvo e crava o tridente | Fica preso no chão |
| Katana *(1.2.0)* | Saque (iai) atravessando o alvo; de costas, embainha devagar | Só cai quando a lâmina entra na bainha |
| Bastão *(1.2.0)* | Quatro golpes (peito, joelhos, de cima, estocada) e uma varrida baixa | Recua a cada golpe e cai na varrida |

---

## 8. Interface (HUD)

*Proposta (mínima, para não poluir a tela):*
- **Contador de combo** perto da mira, só aparece quando o contador é maior que 0 (ex.: `● ● ● ○ ○`).
- Durante o perk: o contador vira uma **barra de tempo** colorida.
- Durante o RT: ícone cinza com o tempo restante.
- **Cooldowns de movimento** (Dash, Slide): ícones pequenos acima da hotbar, só enquanto em recarga.
- **Carga do Heavy Attack:** barra que enche abaixo da mira.
- **Marcador de finisher:** ícone acima do alvo finalizável.
- **Trim** *(1.3.0)*: ícone do molde à esquerda da barra (a Bolsa de Combate fica à direita), com a recarga girando, a duração quando ativa e as cargas do Explorador. Some sem conjunto completo. Os slots do Quick Swap ficam à esquerda dele *(1.3.3; antes se sobrepunham)*.
- **Corrida do Horse Gambler** *(1.3.3)*: a tela de escolha (4 raias com cavalos de verdade) e, no topo da tela, a pista com os cavalos galopando até a chegada e o resultado.

---

## 9. Configuração

Arquivo de **config do servidor** (o servidor decide o balanceamento; o cliente segue):
- Liga/desliga cada sistema: armas, movimentação, combos, finishers, cada encantamento.
- Todos os números marcados como *proposta* neste documento (incluindo o teto de dano do mergulho do Mace e a vida mínima do finisher).
- Opção "combos só contam em PvP" / "só em PvE" / "ambos".
- Chance de livros de encantamento nas estruturas.
- Itens especiais *(v0.4.0)*: seções `bloodTrident`, `reaper`, `abyssBlade`, `earthbreaker`, `crown` (números e perks) e `specialItems` (cair ao morrer com `keepInventory`, avisos no chat). Os rituais ficam em JSON (`data/<namespace>/altar_ritual/`), a tabela de inversão da Ceifadora também (`reaper_inversion/`).
- Trims *(1.3.0)*: seção `trims` com o interruptor geral (`trimAbilitiesEnabled`), o aquecimento (`warmupTicks`) e, por trim, `enabled`, `cooldownTicks` e os números da habilidade (tabela no documento da v1.3.0). Combinações *(1.3.1)*: `trims.combos.inferno` / `.absoluteSilence` / `.storm` / `.custosLegis` / `.timeEye` / `.blizzard` / `.orbitalCannon` / `.bloodGod` / `.perfectGuard` / `.oneVsHundred` / `.rightHand` / `.deadlyJoke` *(1.3.2)* / `.horseGambler` / `.copycat` *(1.3.3)*, cada uma com `enabled`, `cooldownTicks` e os números; `custosLegis.karmaWindowDays` (10) é o período do karma.

Arquivo de **config do cliente**:
- Posição e escala do HUD; esconder HUD de combo.
- Pular/encurtar a animação de finisher na própria tela (só visual).

---

## 10. Notas técnicas

- **Plataforma:** NeoForge `26.2.0.93` para Minecraft 26.2, Java 25, ModDevGradle (MDK oficial 26.2).
- **Encantamentos:** no Minecraft moderno, encantamentos são **data-driven** (arquivos JSON em `data/betterpvp/enchantment/`). Efeitos simples (atributos como alcance e velocidade de ataque) vão no JSON; efeitos com lógica (Pull, Grappling Hook, Double Arrow…) leem o nível do encantamento no código.
- **Obtenção:** tags de encantamento controlam onde cada um aparece (`in_enchanting_table`, `tradeable` etc.). Os de estrutura ficam fora dessas tags e entram nos loot tables das estruturas via **Global Loot Modifiers** do NeoForge.
- **Entrada do jogador:** teclas novas registradas no cliente; cada ação (Dash, Slide, Double Jump, Stab, Heavy Attack, lançar Mace) é enviada ao servidor por um **pacote de rede**. O servidor valida cooldowns e condições antes de aplicar — evita trapaça.
- **Estado por jogador:** contadores de combo, perks, RT e cooldowns guardados em **data attachments** do jogador, sincronizados com o cliente para o HUD.
- **Entidades novas:** projétil do Mace com corrente (com renderização da corrente) e o gancho do Grappling Hook.
- **Atributos vanilla úteis:** `entity_interaction_range` (Reach, Stab), `attack_speed` (Dual Blade, perk 1.8), `jump_strength`.
- **Compatibilidade:** o Minecraft vanilla recente já tem a **lança** com ataques de estocada. A estocada da espada deve ter identidade própria (mais curta e rápida) para não ficar redundante.

### 10.1 Biblioteca de animação

**Definido (v1.4.0):** o mod usa a **[Player Animation Library](https://modrinth.com/mod/player-animation-library)** (PAL, de ZigyTheBird, licença MIT) com o **[Bendable Cuboids](https://modrinth.com/mod/bendable-cuboids)**, que desenha as dobras. Até a 1.3.3 era o Player Animation Core (PAC), um fork da PAL que aceita `bend` no JSON mas não o desenha.

| Item | Valor |
|---|---|
| Versões usadas | PAL `1.2.10`, Bendable Cuboids `2.0.4` |
| Como entram no build | Maven do Modrinth (`pal_version_id` e `bendable_cuboids_version_id` no `gradle.properties`) |
| Dependência do mod | Obrigatórias no cliente; servidor dedicado não precisa |

**O que ela oferece:**
- Animações em **camadas com prioridade**, keyframes no estilo GeckoLib (com easing) e **Molang**.
- `bend` por osso: cotovelos, joelhos e cintura.
- Modificadores (velocidade, fade, espelho); a trava de impacto das finalizações é um deles.

O desenho completo da versão está em [v1.4.0_New_Animations.md](atualizacoes/v1.4.0_New_Animations.md).

**Limitação importante — mobs vanilla:** nenhuma das bibliotecas anima mobs vanilla (zumbi, esqueleto…) sem substituir o modelo deles, o que quebra compatibilidade com outros mods. *Proposta* para a reação do alvo no finisher:
- **Alvo jogador:** usa a Player Animation Library também nele.
- **Alvo mob:** o servidor congela a IA do mob durante o finisher, e o cliente aplica transformações simples no modelo (inclinar, girar, afundar) num evento de renderização, mais partículas, som e tremida de câmera. Isso dá uma reação convincente sem trocar o modelo do mob.

**Quem faz as animações (definido):** eu (Claude) escrevo **animações placeholder** simples direto em JSON para testar o código; você refina ou refaz no Blockbench depois, mantendo os mesmos nomes de arquivo.

**Fluxo de criação das animações:** modelar no Blockbench (plugin de animação de jogador) → exportar JSON → `assets/betterpvp/player_animations/` → disparar pelo código no cliente, sincronizado pelo servidor para todos que estão vendo.

### 10.2 Como a movimentação foi implementada

- **Cliente prevê, servidor valida.** O movimento do jogador no Minecraft é calculado no cliente, então o Dash, o Double Jump e o Slide movem o jogador na hora (sem esperar o ping) e mandam um pacote `movement_action` ao servidor.
- O servidor confere o cooldown (com 2 ticks de tolerância) e aplica o que é dele: zera a distância de queda no Double Jump, gasta a fome do Dash, encolhe a hitbox no Slide e toca partículas e sons para todos.
- O Slide usa o `setForcedPose(SWIMMING)` do NeoForge (sem mixin) só para a hitbox de 0,6 bloco. Os outros jogadores sabem do slide por um attachment sincronizado (`betterpvp:sliding`).
- **Visual do Slide (estilo carrinho, pés na frente):** a renderização de nadar/rastejar é desligada durante o slide; o corpo inteiro inclina 60° para trás em volta do quadril e desce 0,32 bloco (`SlideRenderer`), e a Player Animation Library posa cabeça, braços e pernas (`assets/betterpvp/player_animations/slide.json`, placeholder para refinar no Blockbench).
- **Double Jump:** conta cada aperto da tecla de pulo (não só o estado "segurando"), para não perder um segundo toque rápido entre dois ticks.
- **Limitação conhecida:** um cliente modificado ainda pode se mover como quiser (vale para qualquer mod de movimento); o servidor só impede os efeitos colaterais fora do cooldown.
- Valores na seção `movement` do arquivo `run/saves/<mundo>/serverconfig/betterpvp-server.toml` (um por mundo), ou pela tela **Mods → Project Weaponry → Config**.

### 10.3 Como as armas foram implementadas

- **Servidor decide o dano.** O cliente só manda o que foi apertado (`combat_action`, `offhand_attack`); o servidor escolhe o alvo (raio da mira, parando em blocos), confere cooldown e aplica dano, encantamentos e durabilidade.
- **Estocada:** dano = `attack_damage` × 1,0 + repulsão extra de 0,5 (como um ataque correndo), alcance +1 bloco, só o primeiro alvo, cooldown de 1 s mostrado na hotbar (cooldown de item). Não estoca quando a mira está numa porta, baú, botão, alavanca, cama ou alçapão.
- **Dual Wielding:** cliques alternam as mãos. O golpe da mão secundária é um ataque vanilla com as espadas e os modificadores de ataque trocados de mão só durante o golpe (dano, críticos, encantamentos e durabilidade vêm da espada da mão secundária). +25% de velocidade de ataque por modificador de atributo.
- **Heavy Attack:** tecla `G`, pode carregar com o escudo levantado (o escudo abaixa só no golpe e volta se o botão direito continuar apertado); o servidor mede o tempo de carga sozinho. O multiplicador (1,6 em 50% → 2,0 em 100%) é aplicado no `LivingIncomingDamageEvent` do golpe, e o `CriticalHitEvent` impede crítico em cima dele. Barra de carga sob a mira; −65% de velocidade enquanto carrega.
- **Mace com corrente:** entidade `betterpvp:mace_chain` (não salva no mundo), controlada pelo servidor: vai reto a 1,6 bloco/tick até 8 blocos, volta 40% mais rápido. Acerto direto = dano base do mace (sem bônus de queda) + encantamentos. A onda de impacto empurra mobs, jogadores e itens num raio de 3 blocos (força cheia no centro, metade na borda, com um pouco para cima); o próprio jogador não toma dano de queda do impulso (como a wind charge). Rajada de Vento soma +50% de força por nível. Recarga de 2 s depois que volta. O cliente desenha um **núcleo pesado** (heavy core) girando na ponta da corrente, com elos de `iron_chain` saindo da mão (mesma lógica da linha de pesca). O impacto solta um **anel de partículas** (nuvem + fragmentos do bloco atingido) que se expande até o raio do empurrão.
- **Animações:** `stab`, `parry`, `heavy_charge` e `heavy_swing` em `player_animations/`, geradas (com as dos finishers) pelos scripts de `tools/animations/` (ver o README de lá). A estocada também aparece em primeira pessoa (modo `THIRD_PERSON_MODEL` do PAC: os braços animados substituem as mãos vanilla enquanto ela toca); as outras usam as mãos vanilla em primeira pessoa. Quem age anima na hora; os outros jogadores recebem `play_animation` do servidor.

### 10.4 Como os encantamentos foram implementados

- **Data-driven:** cada um é um JSON em `data/betterpvp/enchantment/`. O Reach é só um efeito de atributo (`entity_interaction_range` +0,5/nível) no JSON; os outros leem o nível no código (`ModEnchantments.level`).
- **Onde conseguir:** os 10 "normais" estão nas tags `non_treasure` (mesa), `tradeable` (bibliotecários) e `on_random_loot`. Chain, Pull, Grappling Hook e Double Arrow estão só na tag `treasure` e entram nos baús das estruturas por Global Loot Modifiers (`data/betterpvp/loot_modifiers/`), com 15% de chance por baú (`structureBookChance` na config). Trial Chambers: baús/cofres de recompensa (normais e ominosos).
- **Escudo:** o escudo não aparece na mesa de encantamento no vanilla, então Wall e Disable só vêm por livros (aldeões) + bigorna.
- **Incompatibilidades:** Grappling Hook × Double Arrow × Multishot × Piercing (Double Arrow aceita Piercing); Pull × Riptide.
- **Efeitos:** Dual Blade (+10% vel. de ataque/nível, maior nível das duas espadas); Stab (+0,5 dano/nível); Heavy Slash (+0,15 no multiplicador/nível na carga cheia); Chain (+3 blocos/nível); Pull (o alvo é arrastado ~70% do caminho até você um tick depois do acerto); Fast Pull (a carga do arco conta 15%/nível mais rápido); Grappling Hook (flecha cravada num bloco → o servidor avisa o cliente, que puxa o jogador a 1,2 bloco/tick e para ao chegar, bater em algo ou após 3 s, sem dano de queda); Double Arrow (segunda flecha 4 ticks depois, da mira atual, gastando 1 flecha do inventário; sem flecha, não sai); Wall (empurra quem acerta o escudo corpo a corpo: 0,5/0,8/1,1); Disable (desativação do escudo −25%/nível sobre os 5 s do machado); Double Jump (+25%/nível); Dash (+1,5 bloco/nível); Slide (+0,25 s/nível e lança para cima os mobs à frente: 0,4/0,6/0,8, uma vez por mob).

### 10.5 Como os combos foram implementados

- **Servidor decide tudo.** Contador, perk e Reload Time ficam no attachment `betterpvp:combos`, sincronizado só com o dono (para o HUD e para os perks que o cliente prevê). Todos os números estão em `combos.<arma>` na config, mais `countHitsOn` (ambos / só jogadores / só mobs).
- **O que conta como acerto:** dano real na vida do alvo. Espada, duas espadas e mace contam golpes corpo a corpo (a estocada e a corrente do mace também). O machado conta só Heavy Attacks que acertam. Arco e besta contam flechas que acertam. O tridente conta Pulls bem-sucedidos. CartPvP conta flechas de arco que acertam um carrinho de TNT.
- **Interrupção:** combos interrompíveis zeram ao levar qualquer dano, quando uma flecha erra (crava num bloco; o Grappling Hook não conta) ou após 3 s sem acertar. Golpe corpo a corpo no ar **não** zera (decisão de implementação: seria punitivo demais com spam de clique).
- **Perks:** Espada = todo golpe com a barra cheia é crítico. Duas espadas = +100 de velocidade de ataque (sem recarga; os frames de invencibilidade do alvo continuam). Mace = `Shift` no ar mergulha a 2,5 blocos/tick, sem dano de queda, com o golpe do mace limitado a 20 de dano. Machado = carga do Heavy Attack pela metade. Arco = flechas ×2. CartPvP = a próxima explosão de carrinho de TNT que você acender (ex.: flecha flamejante) dá ×2 nos outros e ×0,5 em você. Besta = as próximas 3 flechas fazem curva até o alvo mais próximo num cone de 20° (com linha de visão). Tridente = o próximo Pull levanta o alvo e o congela no ar por 2 s (sem gravidade + lentidão).
- **HUD:** embaixo da mira, só para a arma na mão: quadrados para os acertos, barra colorida para o perk (ou quadrados para usos restantes) e barra cinza com segundos para o Reload Time. Com arco, o CartPvP aparece numa segunda linha.

### 10.6 Finisher da espada (cutscene estilo Call of Duty)

**Definido (18/11):** finishers viram mini cutscenes. Gatilho: perk do combo da espada ativo + alvo abaixo de 20% de vida (`finishers.healthThreshold`) + golpe normal nele. Um marcador (partícula vermelha) aparece sobre os alvos finalizáveis.

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–18 | Plano aberto lateral, aproximando devagar | Jogador e inimigo se encaram; o inimigo avança |
| 2 | 18–32 | Baixa, ao lado do jogador, olhando para cima | O inimigo salta com a espada erguida |
| 3 | 32–46 | Olhos do inimigo | A espada acerta o chão vazio (som + faíscas) |
| 4 | 46–68 | Close no rosto do inimigo | "?" sobre a cabeça; o torso do jogador aparece atrás, espada erguida; o inimigo começa a virar |
| 5 | 68–78 | Tela preta | Só o som do corte; o alvo morre no tick 70 |
| — | 78+ | Volta ao jogo | Fade do preto e animação normal de morte |

- **Como funciona:** o servidor manda `finisher` para quem está perto. Todos os clientes posicionam os dois personagens pelo mesmo roteiro (`SwordFinisherTimeline`), e o servidor faz o mesmo com mobs (IA pausada, sem gravidade). Os clientes do atacante e da vítima trocam a câmera por uma entidade invisível (Marker) movida cena a cena, com cortes secos. O HUD some, entram faixas de cinema e a tela fica preta no fim.
- **Regras:** os dois ficam invulneráveis durante a cena. O golpe final é dano enorme de ataque do jogador (armadura não salva, Totem salva). O perk da espada acaba no golpe. Chefes não podem ser finalizados. Enquanto a câmera não é o jogador, o próprio Minecraft ignora o teclado.
- **Limitação:** mobs não têm animação de braços personalizada (só o balanço normal do ataque). Jogadores-vítima usam animações da PAL (`finisher_leap`, `hit_*`).

### 10.7 Finisher de duas espadas (cutscene)

**Definido (18/11):** mesmo estilo da espada, mas o jogador avança e solta uma barragem rápida de golpes; no fim a câmera dá um close na frente do jogador e corta seco de volta ao jogo. Gatilho: perk do combo de Dual Wielding ativo + alvo abaixo de 20% + golpe com as duas espadas.

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–14 | Plano aberto lateral acompanhando | O jogador avança rápido até o inimigo |
| 2 | 14–30 | Por cima do ombro do jogador, com tremida | Barragem: um golpe a cada 3 ticks, alternando as mãos (som, faíscas, inimigo pisca vermelho e recua) |
| 3 | 30–46 | Gira 140° em volta dos dois | A barragem continua |
| 4 | 46–52 | Baixa, de lado | Corte em X: o jogador atravessa o inimigo (morte no tick 50) |
| 5 | 52–64 | Close na frente do rosto do jogador | O inimigo cai atrás dele; corte seco de volta ao jogo (sem fade) |

- O sistema agora aceita vários finishers (`FinisherType` + `FinisherTimeline`); cada arma escolhe o seu pelo perk ativo.

### 10.8 Finisher do machado (cutscene)

**Definido (18/11):** o jogador sobe no ar em câmera lenta e afunda a cabeça do inimigo no chão com uma machadada. Gatilho: perk do combo do machado ativo + alvo abaixo de 20% + golpe com machado (ataque normal ou Heavy Attack).

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–12 | Plano aberto lateral | O jogador se agacha e prepara o salto |
| 2 | 12–40 | Baixa, ao lado do inimigo, girando e fechando o zoom | Salto em câmera lenta: sobe rápido, fica "pendurado" no alto (batimento cardíaco), machado erguido |
| 3 | 40–46 | Lateral próxima, com tremida | Descida acelerada e machadada: cabeça no chão (morte no tick 44), anel de poeira e fragmentos do chão |
| 4 | 46–62 | Recuando, de cima | O inimigo de cara no chão, o jogador em pé sobre ele; corte seco de volta |

- **Cabeça no chão (visual, qualquer mob):** na renderização, o modelo do inimigo é inclinado 75° para a frente e afundado 0,35 bloco; durante a morte ele não tomba de lado (a rotação de morte é desligada enquanto está enterrado).

### 10.9 Finisher do mace (cutscene)

**Definido (18/11):** o inimigo fica desnorteado, procura o jogador em primeira pessoa e o jogador cai do céu em cima dele, com um impact frame no impacto. Gatilho: perk do combo do mace ativo + alvo abaixo de 20% + golpe com o mace.

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–24 | Close no rosto do inimigo, balançando (roll) | O golpe atordoa: flash branco, zumbido no ouvido, "estrelas" girando na cabeça, cabeça cambaleando, visão escurecendo em ondas. No tick 10 o jogador é lançado para o alto (rajada de vento, fora do quadro) |
| 2 | 24–44 | POV do inimigo | Olha para a esquerda, para a direita, para a frente: ninguém. A câmera balança. No fim, ouve um assobio (fantasma) e olha para cima |
| 3 | 44–56 | Close lateral no jogador caindo, a câmera cai junto | Mace erguido com os dois braços, linhas de velocidade (nuvens subindo), FOV abrindo até 92 |
| 4 | 56–76 | Baixa e lateral, parada no impacto, depois tremida e recuo | **Impact frame:** 1 tick branco, cores invertidas, piscada branca, invertido de novo (~5 ticks). Morte no tick 56, explosão de poeira e fragmentos, corte seco de volta |

- **Impact frame:** usa o post effect vanilla `minecraft:invert` (o mesmo de espectar um Enderman), ligado e desligado por frame; o branco é um overlay de tela cheia.
- **Hooks novos no `FinisherTimeline`:** `hideTarget(t)` (cenas em POV, agora usado também pela espada), `flash(t)` (nenhum/branco/invertido), `tint(t)` (cor sobre a tela) e `roll` no `CameraShot`.
- O jogador sobe até 12 blocos; em lugar fechado a câmera da cena 3 pode atravessar o teto. Ao fim, a distância de queda do atacante é zerada.

### 10.10 Finishers do arco: normal e CartPvP (cutscenes)

**Definido (18/11):** duas variantes. Diferente dos outros, o gatilho é uma **flecha de arco** acertando um alvo abaixo de 20% de vida (a flecha some e a cena começa). Com o perk do CartPvP ativo sai a variante do carrinho; senão, com o perk do arco, sai a normal. Os dois personagens **ficam onde estão** (podem estar longe); o payload agora leva a posição do alvo.

**Arco (kill cam):**

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–16 | Por cima do ombro, zoom fechando no alvo | O jogador puxa o arco (rangido da corda, batimentos) |
| 2 | 16–24 | Close de perfil no rosto do jogador mirando | Solta a flecha no tick 24 |
| 3 | 24–48 | Câmera da flecha, girando em volta dela | Flecha em câmera lenta (rápida ao sair, lenta no meio, rápida no fim), rastro de faíscas |
| 4 | 48–54 | Lateral próxima do alvo, tremida curta | A flecha crava no peito (morte no tick 48), o corpo é empurrado para trás |
| 5 | 54–70 | Contraplano ao lado do alvo, teleobjetiva | O jogador lá longe baixa o arco; corte seco de volta |

**CartPvP:**

Gatilho (atualizado em 18/11): com o perk do CartPvP ativo, **acertar uma flecha num carrinho de TNT** que tenha um inimigo finalizável num raio de **5 blocos** (o mais perto é escolhido). O carrinho real some e o da cena toma o lugar dele, então não há explosão de verdade. Na cena 1 a câmera fica perto do carrinho acertado: o pavio acende e ele treme cada vez mais antes de pular. Acertar o inimigo direto com a flecha continua valendo; nesse caso o carrinho vem correndo por trás do jogador, como na tabela abaixo.

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–12 | Rente ao chão ao lado do jogador | Um carrinho de TNT vem correndo por trás (faíscas nas rodas) e é lançado no tick 12 |
| 2 | 12–30 | Acompanhando o carrinho no ar, de lado | O carrinho voa girando e balançando, câmera lenta no topo, pavio aceso (fumaça) |
| 3 | 30–36 | Por cima do ombro olhando para cima | O jogador puxa o arco e atira uma flecha em chamas (tick 34) |
| 4 | 36–44 | Baixa ao lado do inimigo, olhando para cima | O inimigo olha o carrinho em cima dele; a flecha chega |
| 5 | 44–68 | Aberta por trás do jogador, tremendo | Explosão em cima do inimigo: flash branco, explosão grande, fogo e fumaça; morte no tick 44 e o corpo é arremessado longe |

- **Props:** a flecha e o carrinho são entidades **só do cliente** (ids negativos, adicionadas ao `ClientLevel` e removidas no fim), posicionadas pelo roteiro (`FinisherTimeline.props`). Nada de entidade real no servidor: a explosão é só visual e não quebra blocos.
- **Arremesso do corpo:** `FinisherTimeline.deathLaunch()` dá uma velocidade ao alvo logo depois da morte (servidor).
- **Quem recebe a cena:** os dois e todo jogador a até 128 blocos de qualquer um deles (antes era só quem via o atacante).
- O carrinho não dá cambalhota completa porque o Minecraft limita a inclinação do carrinho a ±90°; ele gira no próprio eixo e balança.

### 10.11 Finisher do tridente (cutscene)

**Definido (18/11, ideia do usuário):** o inimigo desnorteado é atingido pelo tridente e puxado muito rápido; o jogador estende a mão como se puxasse o tridente, mas em vez de pegar deixa o inimigo (com o tridente) passar por ele; o inimigo some atrás do jogador e o tridente volta para a mão dele, ainda de costas. Gatilho: perk do combo do tridente ativo + alvo abaixo de 20% + **tridente arremessado** acertando o alvo (golpe corpo a corpo não dispara). Os dois ficam onde estão no começo.

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–20 | Close no rosto do inimigo, balançando | Desnorteado: zumbido, estrelas na cabeça, cabeça cambaleando, visão escurecendo em ondas |
| 2 | 20–32 | Lateral, perto do inimigo | O tridente chega e crava no peito (24); um instante depois (26) o inimigo é arrancado na direção do jogador, muito rápido, e sai do quadro |
| 3 | 32–42 | Ao lado do jogador | Mão estendida puxando; o inimigo vem voando, o jogador dá um passo para o lado (37–40) e o deixa passar |
| 4 | 42–66 | De frente para o jogador, aproximando devagar | O inimigo some atrás dele e cai longe (morte no tick 48, só o barulho e a poeira lá atrás); o tridente volta voando por trás e entra na mão do jogador (58), que não se vira |

- **O tridente de verdade:** some quando a cena começa (a cena mostra o dela). O item volta para a mão principal no tick 58 (se ela estiver ocupada, vai para o inventário; sem espaço, cai no chão). Se a cena for interrompida, o item volta na hora. Tridente que não podia ser recolhido (criativo) não é devolvido, porque o jogador ainda o tem.
- O inimigo voa até o mesmo tanto atrás do jogador quanto veio na frente (8 a 24 blocos), para não mudar de velocidade ao passar.
- `FinisherTimeline.itemReturnTick()` é o gancho genérico para devolver a arma no meio da cena.

### 10.12 Finisher da besta (cutscene)

**Definido (18/11):** "três virotes", tirado do perk da besta (3 virotes teleguiados). Gatilho: um **virote teleguiado do perk** acertando um alvo abaixo de 20% (vale também o último, que já gastou a carga). **Não vale** com besta que tem Grappling Hook, nem com virote de gancho. Os dois ficam onde estão.

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–14 | Baixa, ao lado do jogador agachado | Carrega a besta (sons de carga) |
| 2 | 14–26 | Baixa, ao lado do inimigo | Virote 1 na perna (20): o inimigo cai de joelho |
| 3 | 26–36 | Três closes rápidos na recarga | Recarrega e mira de novo |
| 4 | 36–46 | Por cima do ombro do inimigo, olhando o jogador (teleobjetiva) | Virote 2 no ombro (40), vindo na direção da câmera: o inimigo é jogado para trás |
| 5 | 46–60 | **Pela mira** (janela quadrada escura com cruz) | Zoom, balanço da respiração, batimentos, disparo com recuo (56); virote 3 na cabeça (morte no tick 60) |
| 6 | 60–68 | Lateral | O inimigo cai para trás |
| 7 | 68–76 | Baixa, de frente para o jogador | Ele se levanta e baixa a besta; corte seco de volta |

- **Inimigo de joelho / jogado para trás:** visual, qualquer mob. O modelo afunda 0,4 bloco e inclina (12° para a frente, depois 22° para trás) via `FinisherTimeline.targetSink/targetLean`. Os virotes ficam cravados no corpo e acompanham a inclinação.
- **Jogador agachado:** pose forçada de agachar no cliente (`attackerCrouching`) + animações PAC de mirar e recarregar (provisórias). Pela mira o modelo do jogador some (`hideAttacker`) para a câmera não ficar dentro da cabeça.
- **Mira:** overlay desenhado na tela (`scope`): laterais pretas, bordas escurecidas, cruz fina com ponto vermelho.

### 10.13 Polimento de animações e câmeras (18/11)

**Pedido:** movimentos mais expressivos e menos robóticos; câmeras mais inteligentes, usando profundidade para deixar as cenas mais dramáticas.

**Animações (PAC):**
- **Osso certo:** no PAC, `body` é o jogador inteiro (pernas incluídas) e `torso` é a parte de cima (cabeça e braços acompanham). As animações antigas inclinavam `body`, o que tombava o boneco inteiro como uma tábua. Agora inclinação e torção usam `torso`, e `body` só desce um pouco (`position`) para dar peso.
- **Easing por keyframe** (`"easing": "easeOutBack"` etc.) em vez de interpolação linear; antecipação antes dos golpes, golpe acelerando até o impacto, passar do ponto e voltar, e um assentamento no fim; a cabeça acompanha.
- **Poses que respiram:** a guarda da espada e a queda do mace ficam em loop suave em vez de congelar.
- O PAC também suporta `bend` (dobra no meio do osso), curvas catmull-rom/bezier e o formato do Emotecraft; ainda não usados (dobra de braço/perna precisa ser testada no jogo).
- `stab.json` estava vazio (exportado vazio do Blockbench às 13:10); foi refeito.
- O slide não mudou (já aprovado).

**Câmeras (`finisher/Cinema.java`, usado por todos os finishers):**
- `frame()`: enquadra o assunto num ponto da tela (terços), não sempre no centro.
- `ease/easeIn/easeOut`: aproximações, travellings e órbitas começam e terminam suaves.
- `handheld()`: leve deriva orgânica (câmera "na mão"), forte nas cenas de atordoado.
- `shake()` / `rhythmShake()`: tremida de impacto girando a câmera (não move a posição, então não atravessa nada); `rhythmShake` dá um tranco a cada golpe da barragem.
- `dutch()`: horizonte inclinado em momentos de caos/tensão.
- **Câmera inteligente:** cada plano sabe o que está olhando (`CameraShot.focus`); se houver bloco entre o assunto e a câmera, ela se aproxima para ficar na frente do bloco.
- **Linguagem nova por finisher:** ombro do jogador em primeiro plano (espada, arco, tridente), contraplano pelo ombro do inimigo mostrando o rosto do jogador (barragem das duas espadas), contra-plongée (câmera baixa olhando para cima) no salto e na queda (espada, machado, mace), grande-angular rente ao chão nos impactos, teleobjetiva para tensão a distância, grua subindo no fim do machado (inimigo derrotado visto de cima).
- As faixas de cinema entram deslizando em vez de aparecer de uma vez.

**Comando de pré-visualização:** `/betterpvp finisher <tipo> [distância]` (precisa de cheats/OP) cria um husk com 1 de vida na frente do jogador e toca o finisher na hora, sem combo. Tipos: `sword`, `dual`, `axe`, `mace`, `bow`, `cart`, `trident`, `crossbow`. Distância padrão 3 (corpo a corpo) ou 12 (à distância). `cart` usa a abertura do carrinho acertado, com o carrinho 3 blocos ao lado do husk.

### 10.15 Lança (spear): combos e finisher

**Definido (18/11, ideia do usuário):** trabalhar em cima das duas coisas que definem a lança do vanilla: o **firmar** (segurar o botão de usar e investir; o dano vem da velocidade) e o **Lunge** (o encantamento que dá um impulso a cada estocada, muito usado para se mover).

| Combo | Conta | Interrompível | Janela | Perk | Duração | RT |
|---|---|---|---|---|---|---|
| **Perfuração** | 5 acertos do firmar **voando de elytra** | Não | 20 s | A área de acerto do firmar aumenta | 10 s | 30 s |
| **Lunge** | 5 lunges | Sim | 6 s | Lunge sem tempo de recarga | 10 s | 40 s |

- Os dois aparecem no HUD (duas linhas) com a lança na mão; os números ficam na config (`spearPierce`, `spearLunge`).
- **Como o firmar é contado:** dano de lança causado enquanto o jogador está usando a lança (investindo) e planando de elytra.
- **Como o lunge é contado** (refeito em 27/11, v0.2.0 Etapa C): o jab não tem evento, então o mod acrescenta ao Lunge vanilla um efeito próprio, `betterpvp:lunge_jab` (`data/minecraft/enchantment/lunge.json` = cópia do vanilla + esse efeito). Ele roda dentro do jab, só quando as condições do Lunge passam, com a lança que deu o jab, e funciona mesmo se o jogador trocar de arma no mesmo tick (Troca Rápida). *Ao atualizar o Minecraft, conferir se o `lunge.json` do vanilla mudou.*
- **Perk da Perfuração:** depois do teste de acerto do vanilla, roda um segundo com +1 bloco de alcance e caixa de acerto 1,0 (em vez de ~0,3), com a mesma regra de dano por velocidade; quem o vanilla já acertou é pulado. No cliente, faíscas em círculo na ponta mostram a área maior enquanto você investe.
- **Perk do Lunge:** a força de ataque fica sempre cheia com a lança na mão (dos dois lados), então dá para encadear estocadas. Cada lunge durante o perk gasta **metade da fome** do vanilla (o vanilla gasta 4 de exaustão por nível; o perk devolve 2 por nível logo depois da estocada, antes de virar fome). Continua exigindo fome > 6.

**Finisher** (gatilho: qualquer um dos dois perks ativo + alvo abaixo de 20% + acerto de lança, estocada ou firmar; como esses golpes não passam pelo evento de ataque normal, o finisher começa pelo dano recebido, que é cancelado):

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–30 | Na frente do rosto do inimigo, **seguindo o olhar dele** | O jogador some numa rajada; o inimigo procura para a esquerda e para a direita (batimentos) |
| 2 | 30–44 | Na frente do inimigo, por cima do ombro dele | Ao fundo, o jogador vem em carga por trás (30), atravessa o inimigo na direção da câmera (38) e o ergue na lança (o inimigo arqueia para trás) |
| 3 | 44–70 | Baixa, de herói | O jogador gira a lança e a crava ao lado, posando na frente do inimigo, que cai atrás dele (morte no tick 44) |

- Animações PAC novas (provisórias): `finisher_spear_charge` (corrida com a lança baixa, em loop), `finisher_spear_thrust`, `finisher_spear_pose`.
- `/betterpvp finisher spear` mostra a cena.

### 10.16 Parry (qualquer arma)

**Definido (19/11):** apertar a tecla do parry (padrão `V`) abre uma janela curta. Um golpe **corpo a corpo** que chegue dentro dela é anulado, toca o **som único do parry** e o atacante é jogado um pouco para cima e **travado no ar**. Vale com qualquer arma na mão (ou sem nada).

| | Valor (config `parry`) |
|---|---|
| Janela | 6 ticks (0,3 s) |
| Atacante travado | 50 ticks (2,5 s), sem gravidade, sem se mexer e sem causar dano (fraqueza forte) |
| RT depois de um parry certo | 2400 ticks (**120 s**) |
| RT depois de errar (a janela fecha sem golpe) | 1200 ticks (**60 s**) |

- **Hitstop + impact frame (estilo ULTRAKILL, 19/11):** no parry certo, a tela de quem aparou (e a do atacante, se for jogador) congela por ~0,22 s: um quadro branco (45 ms) e cores invertidas (140 ms), depois tudo volta. É só visual no cliente (congela o relógio do mundo daquele cliente); o servidor continua rodando para os outros.
- Só golpes corpo a corpo (dano cujo atacante é a própria fonte direta); flechas e explosões não são aparadas.
- HUD: uma barra branca "Parry" enquanto a janela está aberta; depois, a barra cinza do RT com os segundos (aparece com qualquer item na mão).
- Animação PAC `parry` (provisória): o braço cruza na frente desviando, o tronco torce.
- Não funciona durante um finisher.
- Rede: estado `PARRY` sincronizado só com o dono; a ação `PARRY` vai pelo mesmo pacote das ações de combate.

### 10.17 Corda do Grappling Hook

O virote do gancho desenha a **corda do laço (lead) do vanilla** até a mão de quem atirou: enquanto voa e enquanto o jogador é puxado até ele. Para isso as flags das flechas (`ARROW_FLAGS`) passaram a ser sincronizadas com os clientes. Para outros jogadores vendo de fora, a corda aparece enquanto o atirador se move na direção do virote.

### 10.18 Sons próprios

16 sons novos em `assets/betterpvp/sounds/`. 13 são **sintetizados do zero** por `tools/sounds/synth.py`; 3 são gravações escolhidas pelo usuário (19/11), importadas por `tools/sounds/import_sounds.py`: a estocada ("Sword Slash 01", Pixabay), a corrente do mace ("Chains", Pixabay, trecho de 1,25 s) e o parry (o "Parry" do ULTRAKILL, via myinstants). Origem e licença em `tools/sounds/SOURCES.md` — **o do parry é áudio de um jogo comercial: trocar ou pedir permissão antes de publicar o mod.** Os sintetizados usam senos, ruído filtrado, parciais metálicas inarmônicas e um reverb simples; todos são mono, para soarem posicionados. Rodar os scripts de novo regera os arquivos iguais.

| Grupo | Sons | Onde tocam |
|---|---|---|
| Parry | `parry.success` (anel metálico "shing"), `parry.fail` | Parry certo / errado |
| Finishers | `finisher.start`, `finisher.kill` | Começo e golpe final de **todos** os finishers |
| | `finisher.impact` | Impactos do machado, mace, CartPvP e lança |
| | `finisher.slash` | Cortes da espada e das duas espadas |
| | `finisher.whoosh` | Passagens rápidas (no lugar do som do phantom) |
| | `finisher.slowmo` | Câmera lenta (salto do machado, disparo do arco) |
| | `finisher.heartbeat` | Batimentos (no lugar do batimento do Warden) |
| Armas | `weapon.stab` | Estocada |
| | `weapon.heavy_charge`, `weapon.heavy_swing`, `weapon.heavy_hit` | Heavy Attack (o volume/tom acompanham a carga) |
| | `weapon.mace_throw` | Lançar o mace com corrente |
| | `weapon.grapple_fire`, `weapon.grapple_reel` | Disparo do gancho e recolher |

Todos têm legenda (subtítulos) em inglês e português.

### 10.19 Testes automatizados (GameTest)

9 testes em `gametest/BetterPvPGameTests.java`, rodados com `gradlew runGameTestServer` (ou `/test runall` no jogo):

| Teste | Confere |
|---|---|
| `combo_full_starts_perk` | N acertos ativam o perk |
| `combo_interruptible_resets_on_damage` | Levar dano zera combo interrompível e não zera o do mace |
| `combo_perk_ends_into_reload` | Depois do perk vem o RT, e no RT não conta |
| `lunge_counts_a_jab` | Uma estocada com Lunge conta como lunge |
| `lunge_ignores_item_swap` | Trocar para a lança não conta |
| `parry_success_freezes_attacker` | Golpe na janela é anulado, RT longo, atacante travado |
| `parry_miss_short_reload` | Janela sem golpe: RT curto; não abre outra janela por cima |
| `heavy_attack_multipliers` | Carga cheia > crítico do machado; soltar cedo cancela |
| `finisher_kills_weak_target` | O finisher mata o alvo no fim da cena |

- O NeoForge não deixa enviar pacotes do mod a quem não tem o canal do mod (o jogador simulado dos testes, ou um cliente sem o mod). O envio do finisher e das animações agora pula esses jogadores em vez de dar erro.

### 10.20 Finisher por tipo de golpe

**Definido (20/11, ideia do usuário):** para equilibrar, a finalização depende do golpe usado. Espada: a **estocada** tem a sua; os outros golpes (normal, correndo, crítico) usam a finalização da espada de sempre. Mace: o **chain** tem uma diferente do ataque normal.

**Espada — estocada** (`SWORD_STAB`; mesmo gatilho do finisher da espada, mas disparado pela estocada, que é uma ação do mod):

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–22 | Lateral na altura do peito, aproximando | O jogador anda calmo até o inimigo e crava a espada no peito dele (16); o inimigo se curva sobre a lâmina |
| 2 | 22–44 | Close dos dois rostos de perfil, aproximação lenta | Batimentos; o inimigo olha a lâmina e depois o rosto do jogador |
| 3 | 44–72 | Baixa, de baixo para cima | O jogador tira a espada (46) e continua andando, passando ao lado; o inimigo cai (morte no tick 48) |

- Animações PAC novas (provisórias): `finisher_stab_walk`, `finisher_stab_plunge`, `finisher_stab_pull`.
- `/betterpvp finisher sword_stab` mostra a cena.

**Mace — chain** (`MACE_CHAIN`; perk do mace + alvo abaixo de 20% + o mace da corrente acertando o alvo; o mace real volta à mão e a cena usa um mace com corrente só do cliente, ligado à mão do jogador):

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–24 | Perto do rosto do inimigo, olhando ao longo da corrente | Só o inimigo e o mace: o mace vem do fundo em câmera lenta e acerta a cara (24); o jogador fica escondido |
| 2 | 24–42 | Baixa, de lado | O inimigo cai de costas no chão (36); a corrente puxa o mace de volta |
| 3 | 42–54 | Aberta, de lado | **De longe, como um chicote:** o jogador, onde lançou, ergue o mace pela corrente num arco alto (~9 blocos) por cima da cabeça; ele para no topo e começa a cair |
| 4 | 54–78 | De cima para baixo, sobre o inimigo caído | O mace desce o mais rápido possível (aceleração cúbica) e esmaga o inimigo (56, morte): quadro branco, cores invertidas, tremida forte, explosão de poeira; o inimigo afunda 0,3 bloco no chão |

- O inimigo fica deitado de costas também enquanto morre (a rotação de morte fica desligada enquanto o roteiro segura a pose); a cena termina depois de o corpo sumir.
- Animação nova (provisória) `finisher_mace_raise`: o braço do chicote sobe por trás do ombro e desce de uma vez (atualizado em 20/11: antes o jogador ia até o inimigo e descia o mace com as duas mãos).
- `/betterpvp finisher mace_chain` mostra a cena (distância padrão 12).

### 10.21 Finishers das duplas (Guardião e Muralha)

**Definido (27/11, pedido do usuário):** as duplas Guardião e Muralha têm finalizações próprias (antes usavam a da espada e a do machado). Gatilho: perk da dupla ativo + alvo abaixo de 20% + golpe normal (no Guardião, a estocada também). O finisher gasta o perk da dupla.

**Guardião — "Contragolpe"** (`GUARDIAN`, [GuardianFinisherTimeline](../src/main/java/com/betterpvp/finisher/GuardianFinisherTimeline.java)):

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–20 | Baixa, por cima do ombro do escudo | O inimigo avança (6) e o último golpe dele bate no escudo (14): faíscas, quadro branco, tremida; o jogador é empurrado um pouco e o inimigo cambaleia |
| 2 | 20–34 | Perfil, na altura da cabeça | Pancada de escudo na cara (26): a cabeça do inimigo vai para trás |
| 3 | 34–52 | Baixa, atrás do inimigo, olhando o rosto do jogador | A espada atravessa (38) e sai pelas costas (morte em 40); pulso vermelho e corte na tela |
| 4 | 52–74 | Alta e aberta | O inimigo cai de costas (o corpo some 20 ticks depois da morte) |

**Muralha — "Aríete"** (`BULWARK`, [BulwarkFinisherTimeline](../src/main/java/com/betterpvp/finisher/BulwarkFinisherTimeline.java)):

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–16 | Baixa, correndo ao lado do jogador (horizonte inclinando) | Investida de escudo com linhas de velocidade e passos pesados |
| 2 | 16–30 | Aberta, de lado | O escudo acerta (16): quadro branco, onda de ar; o inimigo voa ~3 blocos e cai de costas (28) |
| 3 | 30–46 | Alta, sobre o inimigo caído | O jogador anda até ele e ergue o machado com uma mão (40); batimento |
| 4 | 46–70 | No chão, ao lado da cabeça do inimigo, olhando para cima | O machado desce (48, morte): cores invertidas, tremida forte, o chão racha |

- Animações (geradas por `tools/animations/duo.py`): `finisher_guardian_guard`, `finisher_guardian_bash`, `finisher_guardian_riposte`, `finisher_bulwark_charge`, `finisher_bulwark_raise`, `finisher_bulwark_chop`. O escudo é o item vanilla da mão secundária; só o braço esquerdo é animado.
- Sons: os do mod (`guardian.counter`, `bulwark.charge`, impacto, perfuração, corte, slam) + os vanilla do escudo.
- `/betterpvp finisher guardian` e `/betterpvp finisher bulwark` mostram as cenas.

### 10.22 Armas novas (v0.3.0)

- **Itens próprios:** `item/TieredWeaponItem` é a base da adaga, da foice e da luva: registra os 7 tiers com os números do ferro e soma o bônus de dano do material como a espada; dano, velocidade e alcance vêm da config (`weapons.dagger/scythe/glove.*`, trocados pelo `ItemAttributeModifierEvent`). As regras olham as tags (`WeaponRules.isDagger/isScythe/isGlove`).
- **Texturas** geradas por scripts (`tools/textures/daggers.py`, `scythes.py`, `gloves.py`, `bandage.py`), desenho próprio com as cores das espadas vanilla de cada tier. **Pegadas:** a da adaga (invertida) e a da luva (um modelo 3D no punho) foram calculadas com o `tools/animations/rig.py`; a luva é desenhada na mão secundária vazia por `client/GloveClient` (render state na 3ª pessoa, vez da mão secundária na 1ª, com um access transformer).
- **Ações:** furtividade em `combat/Stealth` + `client/StealthClient`; uppercut em `combat/Uppercut`; Soco Pesado em `combat/HeavyPunch` (ações `UPPERCUT` e `HEAVY_PUNCH` do `CombatActionPayload`, alvo escolhido no servidor como na estocada). i-frames curtos em `combat/DaggerMechanics` e `combat/GloveMechanics`.
- **Combos:** Golpe Mortal em `DaggerMechanics`, Colheita em `ScytheMechanics`, Barragem em `Barrage` (a repulsão reduzida em `GloveMechanics.withKnockbackScale`); Brigão em `DuoMechanics` + `HeavyPunch`; Ceifa é `SwapPair.REAP`.
- **Gladiador** em `combat/Gladiator`: o tridente arremessado da mão secundária com espada na principal é marcado (dado persistente da entidade) e, quando é pego, sai do inventário e volta para a secundária. O Pull dele (`EnchantmentEffects`) marca o alvo para o Arpão em vez de contar para o combo do tridente. No cliente, sem o estado do servidor, "o tridente está fora" é qualquer tridente seu no mundo (para o HUD). Config `weapons.gladiator.*`, combo `combos.gladiator`, som `gladiator.harpoon` (o antigo `swap.harpoon`).
- **Finishers:** `DaggerFinisherTimeline` (4 cenas: o inimigo procura, o jogador vem agachado por trás, tapa a boca e esfaqueia 3 vezes, some de novo), `ScytheFinisherTimeline` (3 cenas: avança, ergue o inimigo na lâmina, esmaga no chão) e `GloveFinisherTimeline` (3 cenas: barragem em câmera lenta, close carregando, soco na cara que arremessa ~6 blocos). O finisher da foice também sai pelo uppercut e o da luva pelo Soco Pesado. Animações em `tools/animations/dagger.py`, `scythe.py` e `glove.py`.
- **Sangue:** partícula própria `betterpvp:blood` (`client/BloodParticles`), que o cliente não desenha com `showBlood=false`.
- **Testes:** 103 GameTests (v0.3.0 + v0.2.0 + originais). Os que procuram a entidade no mundo esperam o chunk registrá-la (`whenTracked`), porque no primeiro tick do teste ela às vezes ainda não aparece.

### 10.23 Armas especiais (v0.4.0)

- **Itens:** `item/BloodTridentItem`, `GrimReaperItem` (uma `ScytheItem`), `AbyssBladeItem`, `EarthbreakerItem` e `CrownItem`; a lógica de cada um em `combat/BloodTrident`, `GrimReaper`, `AbyssBlade`, `Earthbreaker` e no próprio `CrownItem` (modificadores de atributo do item, por isso o leite não tira). Regras comuns em `combat/SpecialItems` (queda com `keepInventory`, avisos) e `WeaponRules.isSpecialWeapon` / `isTwoHanded` (sem finisher, sem trocas, trava da mão secundária).
- **Heavy Attack próprio:** `ServerCombat.releaseHeavy` desvia para o Giro (`AbyssBlade.spin`) e o Terremoto (`Earthbreaker.quake`); `WeaponAnimations.heavyCharge/heavySwing` escolhem as animações. O Terremoto bate com `player.attack` em cada alvo (dano e encantamentos do vanilla, com o multiplicador do Heavy Attack) e marca `CombatState.quaking` para os alvos não contarem no combo um por um.
- **Altares:** `altar/AltarBlock` (8 tipos, cada um com cor e partícula), rituais em JSON carregados por `AltarRituals` (campo `"altar"`: o ritual só funciona no seu altar). Worldgen em `data/betterpvp/worldgen/` (estrutura jigsaw de uma peça, `structure_set` com `random_spread`, tag de biomas `has_structure/<altar>`); os NBTs em `data/betterpvp/structure/`. Texturas dos altares em `tools/textures/altars.py`.
  - *Otimização (30/11):* `"max_distance_from_center": 16` (era 80). O altar tem 11×11 e nenhum bloco jigsaw, mas o jigsaw monta um volume desse raio para procurar peças filhas a cada altar gerado: agora são 33×33 blocos em vez de 161×161. **Não use `"size": 0`**: na 26.2 isso não coloca nem a peça inicial (o `addPiece` fica dentro do `if (maxDepth > 0)`), e os GameTests `altar_structure_generates_*` falham.
  - Ao salvar um NBT novo com o bloco de estrutura, rode `python tools/structures/clean_structures.py`. O bloco de estrutura em modo SAVE ia junto no arquivo, o jigsaw o ignora, e sobrava um bloco solto do terreno num canto do altar. Um GameTest falha se algum NBT ainda tiver um.
- **Partículas dos trims** *(v1.4.0)*: formas em `particle/TrimVisuals` (círculo, borda da área, vento, feixe, raio, placas, símbolo...), desenho em `client/particle/TrimParticles`, sprites em `tools/textures/trim_particles.py`. `ServerTrims.castVisual` desenha o círculo e o `TrimAbility.symbol()` de toda habilidade; cada uma desenha o resto. As formas inteiras (`overrideLimiter`) vão a até 96 blocos (`ParticleBurst.FAR_RANGE`), e o que vira para a câmera nunca passa de uma fração da distância até ela (`share`).
- **Partículas dos lendários** *(v1.4.0)*: tipos em `registry/ModParticles` (o que o vetor significa está em cada um), formas em `particle/LegendaryEffects`, desenho em `client/particle/LegendaryParticles` e `PlaneParticle` (deitadas em um plano, `particle/PlaneParticleOptions`), sprites em `tools/textures/particles.py`. Regra: nada pode tapar a visão de quem ataca; uma forma, um pacote (`ParticleBurst`).
- **Gestos** *(v1.4.0)*: `Gestures.thrown` (chamado pelo `use` do item) e `BackSlot.swapWithHand` mandam `throw_*`, `draw_*` e `stow_*`; no cliente, `AttackAnimations.playGesture`.
- **Arma nas costas** *(v1.4.0)*: a tabela `Carry` em `client/render/BackSlotLayer` (face do corpo, eixo do modelo, ângulo, comprimento e posição). Uma arma nova precisa de uma linha lá.
- **Cerimônia do altar** *(v1.4.0)*: `altar/AltarCeremony` paga tudo no início e deixa o resultado como `ItemEntity` do dono sobre o altar; `client/render/AltarRenderer` desenha. Com `altarCeremonyTicks` = 0, `AltarRituals.perform` faz tudo na hora.
- **Modelos:** as 4 armas e a Coroa são geradas por scripts em `tools/textures/` (`grim_reaper.py`, `abyss_blade.py`, `blood_trident.py`, `earthbreaker.py`, `crown.py`; base comum em `forge.py`, o JSON abre no Blockbench), no mesmo espaço dos modelos antigos para não mexer nos `display`. Preview de qualquer modelo: `python tools/textures/model_preview.py <nome> -o preview.png`. O olho da Ceifadora: `client/ReaperEye` (propriedade de modelo `betterpvp:reaper_eye`, `range_dispatch` em `items/grim_reaper.json`), texturas pintadas por `grim_reaper.py`.
- **Partículas próprias** (`client/particle/ModParticleProviders`, sprites de `tools/textures/particles.py`): `blood` (gotas que caem e espirram), `reaper_soul` (alma violeta, Corte Ceifador), `abyss_sweep` (corte preto e carmesim da Lâmina do Abismo), `amber_ember` (brasas âmbar do Terremoto).
- **Bússola do Altar** *(1.1.0)*: o item `item/AltarCompassItem` guarda o tipo de altar no componente `betterpvp:altar_compass` e o alvo no `lodestone_tracker` vanilla (`tracked: false`), então a agulha é a da bússola vanilla. A borda colorida é uma camada a mais pintada pelo tint `betterpvp:altar_compass` (`client/AltarCompassTint`, cor em `AltarBlock.Kind.rgb`). Modelos e textura saem de `tools/textures/altar_compass.py`.
  - Mira sozinha: o `inventoryTick` pede o alvo a cada 2 s, e o cache por região deixa isso de graça enquanto o jogador não muda de região. O uso (botão direito) faz o mesmo na hora e mostra a distância.
  - Busca em `altar/AltarLocator`, nos mesmos anéis e com a mesma grade do `/locate` vanilla, mas sem o `checkStructurePresence` (ele espera o disco com `join()` e travava o servidor de 5 a 300 ms por lugar). Para cada anel, ela pede ao `chunkScanner()` os `structures.starts` salvos de todos os lugares de uma vez, de forma assíncrona. Quando cada resposta chega: salvo com o altar = achou; salvo sem o altar = não tem (chunks gerados antes do altar existir); nunca gerado = `findValidGenerationPoint` (bioma e chão, o mesmo que a geração decidiria).
  - A CPU fica em até 2 ms por tick, somando todas as buscas; só a primeira busca do tick pode passar disso, por um teste, e essa vez gira entre as buscas. Buscas da mesma região se juntam numa só, e o cache guarda a resposta por 5 minutos por dimensão, altar e célula da grade.
  - Medido no mundo de teste (8 altares a partir do spawn): mesmos alvos do vanilla (no do Dragão, um mais perto), ~2–5 ms por tick, picos raros de 20–56 ms. O vanilla travou de 146 a 538 ms em Real, Terra e Trovão.
  - Sem receita: só vem de baús (`loot/AddAltarCompassModifier` + `loot_modifiers/altar_compass_<altar>.json`). O GameTest `altar_compass_not_craftable` verifica que nenhuma receita carregada produz a bússola.
- **Formas de partícula num pacote só** (`util/ParticleBurst` + `network/ParticleBurstPayload`, desenhado por `client/particle/ParticleBurstClient`). Cada chamada de `sendParticles` é um pacote para cada jogador perto, então anéis, arcos, linhas e rastros (Terremoto, crescente da Ceifadora, onda sônica, corrente do Mace, rastro da Alabarda, arco da Lâmina, fio de sangue do Tridente) agora juntam todos os pontos num pacote. O Terremoto, por exemplo, passou de até ~120 pacotes por jogador para 1. Cada ponto é desenhado com as mesmas regras do pacote vanilla, então o visual não muda; quem joga sem o mod recebe os pacotes vanilla. Para um efeito novo desenhado ponto a ponto, use `ParticleBurst` em vez de `sendParticles` num loop.
- **Animações** das armas de duas mãos numa camada própria abaixo da principal (`client/AbyssBladeClient`, que cuida da Lâmina e do Rompe-Terra), geradas por `tools/animations/abyss_blade.py` e `earthbreaker.py`.
- **Testes:** 209 GameTests. O servidor de testes roda na pasta `run/gametest` (sem disputar logs e config com o cliente aberto, e sempre com a config padrão). O `whenEntitiesLoaded` espera os chunks com uma sequência do GameTest, não com `onEachTick`: um corpo de teste que agendava mais ticks de dentro de um `onEachTick` mexia no mapa que o GameTest estava percorrendo e às vezes derrubava o servidor.

### 10.24 Battle Gadgets (1.1.0)

- **Pacote `gadget/`.** `Gadgets` tem o liga/desliga, a recarga compartilhada (uma recarga vanilla por item da lista, então o ícone de todos escurece junto e a duração vem da config) e a imunidade (`#betterpvp:gadget_immune`).
- **Arremessáveis:** uma entidade só, `ThrownGadget` (um `ThrowableItemProjectile` desenhado como o próprio item). O que acontece no impacto vem do item (`ThrowableGadgetItem.onHitEntity/onHitBlock`); um arremessável novo é só um item novo. Os Dardos são `AbstractArrow` (`FlintDart`), para cravar e ser pegos como flecha; o dano base é `dartDamage / velocidade`, porque a flecha vanilla causa velocidade × dano base.
- **Efeitos no mundo são entidades que somem sozinhas, nunca salvas:** a teia no chão (`WebSnare`, o sprite da teia vanilla deitado), a nuvem de tinta (`InkCloud`, invisível, só partículas por `ParticleBurst`) e o campo de estilhaços (`ShardField`, 9 pontas de espeleotema deitadas, posição sorteada pelo id). A nuvem e os campos ficam numa lista estática do servidor (para o alvo dos mobs, a Tinta Brilhante e a carga de vento; e o limite de campos por jogador).
- **Enredado** (`Entangle`): anexo `ENTANGLED_UNTIL` sincronizado, porque a movimentação é prevista no cliente e o `MovementRules` precisa recusar Dash/Double Jump/Slide nos dois lados. Lentidão e sem pulo por modificadores de atributo (o leite não tira). Ao soltar, o anexo vira 0 (sincroniza) e só sai no tick seguinte. Solta com qualquer dano que tenha fonte direta (o Sangramento não tem).
- **Estilhaços:** dano vanilla `stalagmite` com o causador e sem fonte direta (crédito para quem jogou, sem soltar o Enredado).
- **Revestimentos:** componente `betterpvp:blade_coating` (tipo e golpes) na arma; o efeito sai em `LivingDamageEvent.Post` para golpes corpo a corpo com a mão principal; a dica na arma vem de `client/CoatingTooltip`.
- **Itens desenhados por entidades** (o cobweb da teia, o espeleotema dos estilhaços) são criados no primeiro uso, não como constante: as classes que escutam eventos são carregadas enquanto o mod carrega, antes de existirem `ItemStack`s, e o jogo não abria.
- **Loot:** `loot/AddGadgetModifier` (um item sorteado de uma lista, `min`–`max`, chance da config ou do arquivo) e `loot_modifiers/gadgets_*.json`.
- **Texturas:** `tools/textures/gadgets.py` desenha os ícones com as paletas vanilla (flecha, sílex, linha, tinta, espeleotema) e o dardo cravado.
- **Testes:** os que arremessam algo usam `tickingTest`, que força o carregamento da área do teste (o GameTest só faz as entidades andarem no chunk do próprio teste) e espera ela ficar ativa.
- **Grudado** (`HoneyPuddle`): anexo `STICKY_UNTIL` sincronizado, como o Enredado. A poça o renova enquanto alguém está nela, alguns ticks à frente e só quando está perto de acabar (não sincroniza a cada tick); some ~6 ticks depois de sair. Lentidão e meio pulo por modificadores de atributo. Sem regra de golpe: só sai andando.
- **Pedra de Amolar:** componente `betterpvp:sharpened` (golpes restantes) na arma, separado do `blade_coating`. O dano extra entra em `LivingIncomingDamageEvent` e o golpe é gasto em `LivingDamageEvent.Post`, só para golpes corpo a corpo com a mão principal. A pedra tem durabilidade (16).
- **Bolsa de Combate:** componente `betterpvp:combat_bag` (lista de `ItemStackTemplate`, até 3, e o índice escolhido). Só entra o que está na tag `#betterpvp:combat_bag_gadgets` e implementa `BagGadget` (`throwFrom`: o mesmo arremesso do botão direito, sem mexer nas mãos). As teclas mandam `CombatActionPayload` `BAG_THROW`/`BAG_CYCLE` (fora do liga/desliga das armas, dentro do dos gadgets); o servidor acha a bolsa (outra mão, depois a barra da esquerda para a direita), confere a recarga do gadget e gasta um. HUD à direita da barra (`client/CombatBagClient`).
- **Atordoado:** `STUNNED_UNTIL` passou a ser sincronizado (1.1.0), para o `MovementRules` recusar Dash/Double Jump/Slide também no cliente.
- **Túnel dos altares subterrâneos** (`altar/AltarTunnel`): uma feature (`betterpvp:altar_tunnel`) que um biome modifier põe na Escuridão Profunda e nas Cavernas de Espeleotema, no passo `underground_decoration`, logo depois dos altares. No chunk onde começa um Altar do Ceifador ou do Eco, ela procura a caverna de verdade mais perto da câmara (até 20 blocos de lado, só onde a feature pode escrever, ignorando os 3 blocos em volta, que podem ser o alisamento do terreno) e cava um túnel de 2 × 3 até lá, sem mexer em líquidos, blocos inquebráveis ou com block entity.
- **Rede:** `PROTOCOL_VERSION` 9 (ações novas no `CombatActionPayload`, componentes e anexos sincronizados novos).

### 10.25 Trims for the Win (1.3.0)

- **Pacote `trim/`.** `TrimSets` lê `DataComponents.TRIM` das 4 peças na hora (sem cache) e devolve o padrão do conjunto. `TrimAbility` (`tier`, `activate`, `durationTicks`, `tick`, `end`, `charges`, `isMovement`) e o registro `TrimAbilities` (padrão → habilidade; padrão de outro mod não faz nada). `activate` devolve `false` quando não há alvo ou espaço, e a recarga não é gasta.
- **Estado:** anexo `betterpvp:trims` (`TrimState`), sincronizado só com o dono e copiado na morte: recarga por padrão (`padrão#n` por carga), habilidade ativa, tick de fim, aquecimento, e dois campos para a habilidade: `linked` (o id da entidade dela: a onda, a torre, o tornado, a cúpula) e `finished` (acaba antes do tempo: a torre quebrada, a cúpula caída, os vexes mortos).
- **Regras** em `ServerTrims` (tick do servidor): aquecimento, peça tirada, morte e saída acabam com a habilidade; a recarga começa no fim. Ação `TRIM_ABILITY` no `CombatActionPayload` (tecla `Y`); as de movimento respeitam `MovementRules.canUseAbilities`.
- **Buffs** por `TrimEffects.give/takeBack`: se a habilidade acaba antes, o efeito só sai se ainda for o que ela deu (mesmo nível, sem mais tempo do que ela tinha), nunca o de uma poção.
- **Alvos:** `TrimTargets.isEnemy` (não é o dono, nem pet dele, nem do mesmo time) e `resistsControl` (chefes, com a anotação no boneco).
- **Entidades só de partículas, nunca salvas:** `CoastWave`, `FlowTornado`, `WardDome` (desenhadas por um renderer vazio) e `ClayTower`, que tem colisão e é desenhada no cliente com blocos de terracota (`ClayTowerRenderer`). Vexes e balas de shulker são vanilla, marcados por tag; os salvos no disco somem ao carregar.
- **Eventos usados:** `LivingIncomingDamageEvent` (+20% da Sentinela, metade do dano no Focinho, armadura ignorada do Silêncio por `addReductionModifier(Reduction.ARMOR)`), `MobEffectEvent.Applicable` (Wither da Costela), `ProjectileImpactEvent` (balas do Pináculo), `EntityJoinLevelEvent` (vexes e balas órfãos).
- **Clima:** no 26.2 ele é um só para o servidor (`MinecraftServer.setWeatherParameters`), então a chuva da Maré vale em todas as dimensões com clima.
- **Animação:** a de `TrimAbility.castAnimation()` (`trim_*` em `tools/animations/trim.py`; uma por tipo de habilidade desde a v1.4.0, antes só `trim_cast`), mandada pelo servidor a todos, inclusive a quem ativou (o cliente só pede, não sabe se saiu). Só braços, itens e tronco: as pernas ficam com o vanilla.
- **Cliente:** `client/TrimClient` desenha o ícone (o próprio molde vanilla, sem textura nova) e a dica da armadura (`ItemTooltipEvent`). Os sons são todos vanilla; as partículas, até a v1.3.3.
- **Rede:** `PROTOCOL_VERSION` 11.

### 10.26 Combinações de trims (1.3.1)

- **`TrimCombo`** (nome, as 4 `Piece` de padrão + material na ordem de `TrimSets.ARMOR`, habilidade, ícone) e o registro **`TrimCombos`** (`worn` pula as desligadas). **`TrimLoadout.of`** é o que a tecla usa: a combinação vestida, senão o conjunto completo; `id` é o do padrão (`minecraft:coast`) ou o da combinação (`betterpvp:inferno`), e serve de chave da recarga e da habilidade ativa em `TrimState`, então `ServerTrims`, o HUD e o aquecimento não mudaram de forma. `TrimAbilities.byId` também acha as combinações.
- **`TrimAbility.refusal`**: por que o jogador não pode usar (o Custos Legis sem a tag `CustosLegis` nem `Permissions.COMMANDS_GAMEMASTER`); mostrado na barra de ação, sem gastar a recarga.
- **Silêncio Absoluto:** `Stealth.trueInvisibility` usa a Furtividade da adaga com `StealthData.unbreakable` (sincronizado): só o tempo ou um `Stealth.end` (revelação) acabam com ela; sem rastro, sem pose e sem Reload Time.
- **Tempestade:** chuva só de partículas (`FALLING_WATER`, `RAIN`, nuvens de fumaça) com `Heightmap` para achar o chão. A Correnteza fora d'água é feita pelos eventos `PlayerInteractEvent.RightClickItem` (começa a carregar) e `LivingEntityUseItemEvent.Stop` (o lançamento do `TridentItem.releaseUsing`), nos dois lados, porque o vanilla confere `isInWaterOrRain` no cliente e no servidor. O raio é um `LightningBolt` visual; o dano é somado ao golpe no `LivingIncomingDamageEvent` (no máximo um por inimigo a cada 10 ticks), e o dano da própria chuva não chama raio.
- **Karma:** anexo `betterpvp:karma` (`Karma.Count`: mortes e período), salvo e copiado na morte; contado no `LivingDeathEvent` (`getEntity` da fonte, senão `getKillCredit`). Período = `getOverworldClockTime() / 24000 / karmaWindowDays`.
- **Rede:** `PROTOCOL_VERSION` 12 (o `StealthData` ganhou `unbreakable`).

### 10.27 Códice: o guia interativo (1.3.1)

- **`client/codex`**: `CodexScreen` (a tela), `CodexCategory` (as 9 abas e as cores), `CodexEntry` (uma função: ícone, versão, teclas, links, o que o suporte veste, textos) e `CodexCatalog` (a lista). `GuideItem.opener` agora abre o `CodexScreen`; o `WRITTEN_BOOK_CONTENT` do item continua, então o atril mostra as páginas antigas.
- **Textos:** `guide.betterpvp.e.<id>` e `.desc` (linhas separadas por `
`; uma linha que começa com "• " vira item de lista), lidos com `Language.getOrDefault`, então "%" não precisa de escape. Interface em `guide.betterpvp.ui.*`, abas em `guide.betterpvp.cat.*` e o que cada tecla faz em `guide.betterpvp.k.*`. Os textos são procurados a cada vez, então mudar de idioma vale na hora.
- **Trims e combinações** não têm texto próprio: vêm de `TrimAbilities.all()` (novo) e `TrimCombos.all()`, com os nomes e descrições que a dica da armadura já usa, e com `cooldownTicks`/`durationTicks`/`charges`/`isEnabled` do servidor (config sincronizada). O material de cada peça aparece com o nome e a cor do registro.
- **Selo NOVO:** `since` igual à versão do mod (`ModList`); `updated(versão)` marca AJUSTADO enquanto a versão do mod for aquela (1.3.2). As combinações novas entram em `COMBO_SINCE`, e as ajustadas em `UPDATED_COMBOS` *(1.3.3)*. A aba Novidades junta os dois.
- **Suporte de armadura:** um `ArmorStand` do cliente que nunca entra no mundo, desenhado com `GuiGraphicsExtractor.entity` como o `InventoryScreen`, mas com `bodyRot` livre (gira sozinho até ser arrastado).
- **Para acrescentar uma função:** uma linha em `CodexCatalog.build()` e duas chaves em cada idioma (o script que gerou as atuais ficou fora do repositório; edite os JSON direto).

### 10.28 Combinações da 1.3.2

- **`trim/TimeEyeAbility`**: a Fraqueza vem de `TrimEffects.give` e volta em `end`. O parry é um `LivingIncomingDamageEvent` (prioridade HIGH) que cancela todo dano com `getEntity` ou `getDirectEntity` de outra entidade e chama **`ParryMechanics.deflect`**, o efeito do Parry separado da janela e da recarga (som, faíscas; para golpe corpo a corpo também hitstop, impulso, congelamento e Riposte).
- **Câmera Lenta** (`trim/SlowMotionEffect`, efeito `betterpvp:slow_motion`): não existe tick rate por entidade no vanilla, então o efeito multiplica atributos pela escala `s` (`timeScale`, 0,4): velocidade de movimento e de voo, velocidade de ataque, força do pulo e velocidade de quebra por `s`, e a **gravidade por `s²`**, para o pulo ter a mesma altura e levar `1/s` do tempo. O uso de itens fica mais lento no `LivingEntityUseItemEvent.Tick` (a duração ganha 1 tick nos ticks que o tempo "pula").
- **Aura:** a cada 2 ticks, os inimigos (`TrimTargets.isEnemy`) que são jogadores, `Enemy` ou manequins dentro do raio recebem 6 ticks de Câmera Lenta; sair do raio ou o fim da habilidade deixa o efeito acabar sozinho. Chefes (`resistsControl`) não são afetados.
- **Nevasca** (`trim/BlizzardAbility`): usa o congelamento vanilla. A cada tick, `setTicksFrozen` sobe o bastante para vencer os 2 que o vanilla tira fora da neve fina e chegar a `getTicksRequiredToFreeze` em `freezeSeconds`; a lentidão, a tela e o dano (1 a cada 40 ticks, mais para os mobs de `FREEZE_HURTS_EXTRA_TYPES`) são do vanilla, e `canFreeze` (couro) é respeitado. A água vira `FROSTED_ICE` como o `ReplaceDisk` do Passos Gelados, só com o jogador no chão.
- **Canhão Orbital** (`trim/OrbitalCannonAbility`): dá a `item/OrbitalRodItem` (o item da mão vai para um espaço livre e volta no fim) por `rodTicks` *(v1.4.0)*. O anzol é um `trim/OrbitalHook`, o `FishingHook` vanilla mais rápido e com linha de `range` + 8 blocos (o vanilla rompe a 32; `shouldStopFishing` aberto no access transformer). Puxar (`reel`) guarda o alvo, o chão embaixo do anzol, e recomeça o tempo da habilidade; sem puxar, `state.refund` devolve a recarga. A vara só existe enquanto `keepsRod`: fora disso o próprio item se apaga. O alvo fica num mapa por jogador até o `end`; depois de `delayTicks`, `PrimedTnt` com o jogador de dono caem de 24 blocos acima, retos (velocidade −1,6), em anéis: uma no centro e `round(radius / ringSpacing)` anéis igualmente espaçados, cada um com `max(6, 2πr / ringSpacing)` TNT, os anéis ímpares girados meio passo. O pavio é 22 + anel × `ringDelayTicks`, então a explosão se espalha do centro para fora (12 e 3: 1 + 6 + 13 + 19 + 25 = 64). A tag `betterpvp.orbital_tnt` faz o `ExplosionEvent.Detonate` limpar os blocos quando `breakBlocks` é falso.
- **Deus do Sangue** (`trim/BloodGodAbility`): a cada tick, as bestas nas duas mãos com `CHARGED_PROJECTILES` que ainda não são o fogo de sangue trocam cada projétil por um `FIREWORK_ROCKET` com `Fireworks(1, fireworkExplosions)` (o vanilla dá 5 + 2 por explosão de dano, num raio de 5).
- **Guarda Perfeita** (`trim/PerfectGuardAbility`): com um item de `BLOCKS_ATTACKS` em uso, o `LivingIncomingDamageEvent` (HIGH) cancela o dano antes do `applyItemBlocking` vanilla, então não há ângulo, nem atraso de levantar, nem `blockUsingItem` (o desarme do machado). Respeita o `bypassedBy` do escudo, gasta a durabilidade e toca o som dele. A absorção sobe um `MAX_ABSORPTION` temporário; o `tick` também tira a recarga do escudo, se houver.
- **Um Contra Cem** (`trim/OneVsHundredAbility`): a cada 10 ticks conta os inimigos (`isEnemy` e jogador, `Enemy` ou manequim) e dá Resistência e Força de 20 ticks no nível `min(maxLevel, inimigos / enemiesPerLevel)`.
- **Braço Direito** (`trim/RightHandAbility`): aliado = jogador com `isAlliedTo` (mesmo time) a até `range`; `refusal` sem aliado. O `LivingIncomingDamageEvent` (LOW) do aliado tira `sharedDamage` do dano e o aplica ao guarda como `generic` (armadura e Resistência valem; uma trava evita repassar de novo); o impulso tem 1 s de espera. O elo cai a mais de 2 × `range`.
- **Piada Mortal** (`trim/DeadlyJokeAbility`, `trim/ClownDecoy`): a invisibilidade é a `Stealth.trueInvisibility` do Silêncio Absoluto. As cópias são `Mannequin` vanilla (o cliente desenha sem nada do mod) com o `PROFILE` do jogador, cópia do equipamento e `hide_description`; correm em leque a 0,26 bloco/tick, nunca são salvas e não deixam itens. Um golpe numa cópia dá Cegueira e `indirectMagic` (crédito do jogador) a quem bateu e cura o jogador.
- **Rede:** sem mudança (`PROTOCOL_VERSION` 12). Ícone do efeito gerado por `tools/textures/slow_motion.py`.

### 10.29 Combinações da 1.3.3

- **Horse Gambler** (`trim/HorseGamblerAbility`, `trim/HorseRace`): a corrida vive fora da habilidade (um mapa estático, `ServerTickEvent.Pre`), porque um desafiante que vence o duelo continua montado depois que o apostador cai. Fases: `PICK` (o apostador escolhe vencedor e último; `pickTicks`, depois sorteado), `BET` (jogadores a até `radius`; `betTicks`, depois sorteado; sem ninguém em volta, pula), `RUN` (`raceTicks`, a animação) e `RIDE` (`durationTicks`). A ordem de chegada é `[vencedor, os dois do meio embaralhados, último]`. A duração da habilidade começa como o máximo das fases e é encurtada para `durationTicks + 1` na largada (`activeStart`/`activeEnd`), um tick depois do julgamento dos duelos.
- **Cavalos e lanças:** `Horse` domado, selado, da cor do vencedor, com Velocidade `speedLevel` (efeito), a tag `betterpvp_race_horse` e o UUID num conjunto vivo: o `EntityJoinLevelEvent` recusa um que sobrou de um save. Ninguém além do dono monta (`EntityMountEvent`); morto, não solta nada. A lança é uma `DIAMOND_SPEAR` com Afiação e `custom_data` `betterpvp_race_spear` = id da corrida: some no fim, ao jogar fora (`ItemTossEvent` cancelado), nos drops da morte e no login.
- **Duelos:** um por aposta certa, contra o apostador. `LivingDamageEvent.Post` soma o dano de cada lado; uma morte entre eles decide na hora, senão ganha quem causou mais quando a corrida acaba (empate: ninguém). O vencedor ganha +1 de Velocidade, a corrida inteira de novo e a recarga: o apostador com `TrimState.refund` (o `ServerTrims.end` apaga a recarga em vez de começá-la), o desafiante com as recargas do que ele veste apagadas.
- **Rede:** `HorseRacePayload` (servidor → cliente: fase, prazo, ordem, aposta, resultado) e `HorseRacePickPayload` (cliente → servidor, conferido lá); `PROTOCOL_VERSION` 13. Só vai para quem tem o canal (um cliente sem o mod aposta num cavalo sorteado). Cliente: `client/HorseRaceScreen` (a tela; teclas 1-4) e `client/HorseRaceClient` (estado, a pista no HUD com `Horse` renderizados de lado como o suporte do Códice, e a tecla do trim reabrindo a tela fechada). O progresso de cada cavalo é `t / chegada` mais uma oscilação `0,1 · sin(π·base) · sin(9t + 2,1·cavalo)` que some na largada e na chegada, então a ordem final é sempre a do servidor.
- **Copycat** (`trim/CopycatAbility`, `trim/CopycatPowers`): o `LivingDeathEvent` (LOWEST) guarda, por jogador, o que a última morte deixa: `AbilityCopy` (o id do conjunto ou combinação do jogador; de um Copycat, o que ele copiava), `EffectsCopy` (os efeitos benéficos dele), `PowerCopy` (o poder do mob) ou `NothingCopy`. A aranha e o vex emprestam habilidades de trim (`minecraft:wild`, `minecraft:vex`). `refusal` sem cópia ou sem poder, sem gastar a recarga. A cópia roda **como** a habilidade copiada: `TrimState.running` (sincronizado) guarda o id dela e `TrimState.isActive(id)` aceita `active` ou `running`, então as regras dela (o fogo do Inferno, a escalada da Selvagem no cliente...) valem; a duração é a dela, a recarga é a do Copycat. Os poderes são `TrimAbility` próprias (`CopycatPowers.Power`, id `betterpvp:copycat/<mob>`): a explosão do creeper (3, carregado 6) cancela o dano de explosão no próprio jogador durante o `explode`, e só quebra blocos com `breaksBlocks`.

### 10.14 Ordem sugerida de implementação

1. ✅ Projeto base NeoForge 26.2 + config + dependência da biblioteca de animação. (rede entra junto com a primeira feature)
2. ✅ Movimentação (Dash, Double Jump, Slide) — testada.
3. Armas: ✅ Stab → ✅ Dual Wielding → ✅ Heavy Attack (testados) → ✅ Mace com corrente (testado).
4. ✅ Encantamentos: os 14 testados.
5. ✅ Sistema de combos + HUD (testado).
6. Finishers: ✅ espada (testado) → ✅ duas espadas (testado) → ✅ machado (testado) → ✅ mace (testado) → ✅ arco + CartPvP (testado) → ✅ tridente (testado) → ✅ besta (testado). Todas as armas têm finisher.
7. ✅ Polimento de animações e câmeras (testado; tremor da câmera corrigido).
8. ✅ Lança: combos Perfuração e Lunge e finisher testados (Lunge corrigido e com metade da fome no perk).
9. ✅ Parry (com hitstop + impact frame), corda do Grappling Hook e sons próprios (testados).
10. ✅ GameTests: 218 testes automáticos passando (02/12), um arquivo por assunto em `gametest/`.

---

## 11. Decisões e pontos em aberto

### Decidido na revisão

| # | Assunto | Decisão |
|---|---|---|
| 1 | Estocada vs. escudo | Escudo bloqueia; estocada com `Shift` + botão direito |
| 2 | Tecla do Heavy Attack | Tecla dedicada (padrão `G`) |
| 3 | Dual Blade | Só funciona com duas espadas |
| 4 | Níveis | Reach vai até II, Disable até III; Pull, Grappling Hook e Double Arrow ficam nível I |
| 5 | Quando o RT começa | Quando o perk termina |
| 6 | Perk da Besta | 3 disparos teleguiados, RT 45 s |
| 7 | Mergulho do Mace | Teto de dano configurável |
| 8 | Grappling Hook em entidade | Flecha normal (só puxa em bloco) |
| 9 | Double Arrow | Consome duas flechas |
| 10 | Obtenção | Besta → Postos de saqueadores; Tridente → Ruínas oceânicas; Mace → Trial Chambers; resto → mesa e aldeões |
| 11 | Finishers | Combo completo + vida baixa, com animação |
| 12 | Disparo do finisher | Automático no próximo ataque no alvo marcado |
| 13 | Finisher no PvP | Mata direto (Totem ainda salva) |
| 14 | Vida para finalizar | Abaixo de 20% (configurável) |
| 15 | Animações | Claude faz placeholders em JSON; refinadas depois no Blockbench |
| 16 | Versão e biblioteca | Minecraft 26.2 + Player Animation Library e Bendable Cuboids (desde a 1.4.0) |

### Ainda em aberto

Nenhuma decisão de design pendente. Os números marcados como *proposta* serão ajustados nos testes, pela config.
