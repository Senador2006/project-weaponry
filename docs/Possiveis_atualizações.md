# Ideias de novas Features e atualizações

> Mesmas convenções do [DESIGN.md](DESIGN.md): **Definido** = sua ideia original; *Proposta* = número ou regra que eu preenchi para a ideia ficar completa (tudo isso vai para a config). `20 ticks = 1 s`.
> Os números das armas novas usam o **tier de ferro** como referência.

---

## Índice

1. [Antes de tudo: infraestrutura comum](#0-antes-de-tudo-infraestrutura-comum)
2. [Armas novas](#1-armas-novas) — Adaga, Foice, Luva
3. [Duplas (combos entre armas)](#2-duplas-combos-entre-armas) — empunhadura e Troca Rápida (attribute swapping)
4. [BackSlot](#3-backslot)
5. [Armas especiais (One of a kind)](#4-armas-especiais-one-of-a-kind)
6. [Ideias novas](#5-ideias-novas)
7. [Ordem sugerida](#6-ordem-sugerida)
8. [Pontos em aberto](#7-pontos-em-aberto)

---

## 0. Antes de tudo: infraestrutura comum

Até agora o mod só **mexe em itens vanilla**; as armas novas são os **primeiros itens próprios**. Isso traz trabalho que vale fazer uma vez só, antes da primeira arma:

| Peça | O que é | Usada por |
|---|---|---|
| **Registro de itens** (`ModItems`) | Itens, aba no modo criativo, modelos, texturas, receitas, traduções | Todas as armas novas |
| **Tiers** | Uma versão por material, como a espada (madeira, pedra, cobre, ferro, ouro, diamante, netherite pela mesa de ferraria) | Adaga, Foice, Luva |
| **Tags** `betterpvp:daggers`, `scythes`, `gloves` | Os encantamentos e combos olham a tag, não o item; outros mods podem entrar na tag | Encantamentos, combos |
| **Regra de i-frames para armas rápidas** | Ver abaixo | Adaga, Luva |
| **Teste "está nas costas"** (`isBehind`) | Ver abaixo | Adaga, Backstabbing |
| **Efeito Sangramento** (`betterpvp:bleeding`) | Ver abaixo | Foice, Tridente de Sangue |

**Problema dos i-frames (importante):** no vanilla, depois de levar dano o alvo fica 10 ticks (0,5 s) quase imune. Uma arma que bate mais rápido que 2×/s perde quase todo o dano. A adaga (2,4 golpes/s ≈ 8 ticks) e a luva (3 golpes/s ≈ 7 ticks) cairiam nisso.

- *Proposta:* golpes de adaga deixam o alvo imune por **6 ticks** e de luva por **5 ticks** (em vez de 10). O mod já zera `invulnerableTime` em dois lugares ([EnchantmentEffects.java:125](src/main/java/com/betterpvp/combat/EnchantmentEffects.java:125), [FinisherManager.java:418](src/main/java/com/betterpvp/finisher/FinisherManager.java:418)), então o caminho já é conhecido.

**Teste de costas:** o atacante está "nas costas" se estiver dentro de um cone de **120°** atrás do alvo (usa a rotação do corpo do alvo, não a da cabeça, para o alvo não "se defender" só virando a câmera). *Proposta:* ângulo configurável.

**Sangramento:** dano periódico que **ignora armadura** (tipo de dano com a tag `bypasses_armor`), mas respeita Resistência e encantamento Proteção não ajuda.

- *Proposta:* **1 de dano a cada 30 ticks** por 10 s (≈ 6,5 de dano = 3 corações). Não acumula; aplicar de novo só renova o tempo. Leite e a **Bandagem** (§5) curam.
- Visual: partículas vermelhas (pó de redstone) pingando. Config do cliente: "mostrar sangue" liga/desliga as partículas vermelhas das finalizações também.

**Comparação de números (tier ferro):**

| Arma | Dano | Vel. de ataque | Dano/s | Alcance |
|---|---|---|---|---|
| Espada (vanilla) | 6 | 1,6 | 9,6 | 3 |
| Machado (vanilla) | 9 | 0,9 | 8,1 | 3 |
| **Adaga** | 4 | 2,4 | 9,6 | 2,5 |
| **Foice** | 7,5 | 1,2 | 9,0 | 3,5 |
| **Luva** | 3 | 3,0 | 9,0 | 2,5 |

A ideia é que nenhuma arma nova seja simplesmente "melhor": o dano por segundo fica parecido e cada uma ganha pela **mecânica** (costas, uppercut, barragem).

---

## 1. Armas novas

### 1.1 Adaga

**Definido:** arma com menos cooldown e com dano menor que o da espada.

*Proposta:* números na tabela acima. Receita: 1 material em cima de 1 graveto (a pá usa 2 gravetos, então não conflita).

#### Ação: Furtividade

**Definido:** segurando `Shift` por 3 segundos, o jogador fica totalmente invisível; acaba quando ataca ou sai do `Shift`.

*Proposta de funcionamento:*

- Precisa estar **agachado e sem correr** (agachar correndo continua sendo o **Slide**, então não há conflito). Pode andar agachado durante a carga.
- Uma barra pequena perto da mira enche em 3 s; quando completa, toca um som baixo e o jogador some.
- "Invisível de verdade" para os outros: corpo, armadura, item na mão, nome e sombra somem. Mobs perdem o alvo e não miram mais no jogador.
- **Também acaba ao:** levar dano, trocar de item ou começar a correr.
- **Duração máxima:** 15 s; depois disso, ou quando acaba, **RT de 10 s** antes de poder carregar de novo.
- **Contra-jogo** (para ser justo no PvP):
  - Andando, sai uma distorção leve de partículas a cada ~1 s; parado, nada.
  - Os passos continuam fazendo som (a não ser com o encantamento **Silencioso**, §5).
  - Efeito Brilho (flecha espectral) revela o jogador.
  - A hitbox continua lá: quem golpear o ar no lugar certo acerta.
- **Emboscada:** o primeiro ataque saindo da invisibilidade é sempre crítico.

*Opcional (botão direito ainda está livre na adaga):* **arremessar a adaga**, dano baixo, a adaga cai no chão e precisa ser pega de volta. Dá para deixar para depois.

#### Encantamento: Backstabbing (I–III)

**Definido:** aumenta o dano de ataques nas costas do inimigo.

- *Proposta:* **+15% de dano por nível** nas costas (×1,15 / ×1,30 / ×1,45).
- *Proposta de obtenção:* encantamento de estrutura, nos baús das **Cidades Antigas** (o tema furtivo combina, igual ao Swift Sneak do vanilla).

#### Combo: Golpe Mortal

**Definido:** 3/3 ataques nas costas do inimigo, não interrompível. Perk: o próximo ataque nas costas tira metade da vida; pela frente, tira 1/3.

*Proposta:*

- Janela: **10 s** entre acertos.
- **"Metade da vida" = metade da vida *atual*** (não da máxima). Assim o golpe nunca mata sozinho: ele deixa o alvo perto dos 20% e o **finisher** é quem mata. Fica forte, mas não vira um "one shot" saindo da invisibilidade.
- O dano do golpe ignora armadura (é porcentagem).
- **Perk dura 15 s.** O golpe forte é gasto no primeiro acerto, mas o perk continua ativo até o tempo acabar, para o finisher poder sair no golpe seguinte.
- RT: **45 s**.
- Mobs com mais de 100 de vida máxima: o golpe tem teto de **20 de dano** (senão tira 150 de um Wither).

#### Finisher

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–30 | Acima do inimigo, girando devagar | O inimigo olha em volta e não acha o jogador (batimentos). *Dá para reaproveitar a cena 1 da lança.* |
| 2 | 30–50 | POV do jogador agachado | O jogador se aproxima por trás do inimigo, devagar |
| 3 | 50–72 | De lado, mostrando os dois | O jogador tapa a boca do inimigo e o esfaqueia nas costas (golpes em 54, 60, 66; morte em 66) |
| 4 | 72–90 | De cima | O inimigo cai de bruços no chão; o jogador some de novo na invisibilidade |

- A cena 2 é a única câmera em primeira pessoa até agora. *Mais simples:* câmera colada atrás da cabeça do jogador, mostrando o braço com a adaga.
- Animações PAC: `dagger_stealth`, `finisher_dagger_sneak`, `finisher_dagger_stab`; o inimigo: `finisher_victim_look_around` (já existe algo parecido na lança).
- Sons novos: `dagger.stealth_in`, `dagger.stealth_out`, `dagger.backstab`.

---

### 1.2 Foice

**Definido:** cooldown e dano entre a espada e o machado.

*Proposta:* números na tabela acima, **+0,5 bloco de alcance** e varredura (Sweeping) num arco maior que o da espada. Receita: 3 materiais em cima, graveto no meio e outro na diagonal de baixo.

#### Ação: Uppercut

**Definido:** botão direito dá um uppercut, com dano um pouco maior que o ataque normal, mas com mais tempo de recarga.

*Proposta:*

- Dano: **110%** do ataque normal com a barra cheia.
- Joga o alvo **~2 blocos para cima**. Combina com o Double Jump: dá para subir atrás e continuar batendo no ar.
- Cooldown: **3 s**.
- Contra escudo: o escudo bloqueia o dano, mas a foice "engancha" e o abaixa por 1 s (abre a guarda).

#### Encantamento: Uppercut (I–III)

**Definido:** aumenta o dano do uppercut.

- *Proposta:* **+15% de dano por nível** e um pouco mais de altura (+0,3 bloco por nível). Mesa e aldeões.

#### Combo: Colheita

**Definido:** 5/5, interrompível. Perk: o próximo ataque causa sangramento no inimigo por 10 segundos, ignorando a armadura.

*Proposta:*

- Usa o efeito **Sangramento** da §0.
- Perk dura **10 s** ou até o golpe que aplica o sangramento; RT **30 s**.
- Uppercuts contam para o combo.

#### Finisher

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–16 | Aberta, mostrando os dois | O jogador avança para o inimigo |
| 2 | 16–40 | Baixa, de baixo para cima | O jogador crava a foice por baixo e ergue o inimigo no ar (partículas de sangue) |
| 3 *(proposta)* | 40–60 | Recua, de lado | O jogador gira a foice num arco e bate o inimigo no chão (morte em 44): poeira, tremida |

- Animações PAC: `scythe_uppercut`, `finisher_scythe_lift`, `finisher_scythe_slam`.

---

### 1.3 Luva

**Definido:** rápida e destrutiva, cooldown rápido e dano menor.

*Proposta:*

- **Um item só representa o par.** O botão esquerdo alterna os braços (reaproveita a alternância do Dual Wielding).
- Números na tabela acima. Precisa da regra de i-frames da §0, senão não funciona.
- Receita: couro + material.

#### Ação: Soco Pesado

**Definido:** botão direito dá um soco pesado, com mais tempo de cooldown.

*Proposta:* **250%** do dano de um soco, repulsão forte (como o machado com carga cheia), cooldown **2 s**.

#### Encantamento: Boxing (I–III)

**Definido:** aumenta o dano geral dos socos.

- *Proposta:* **+0,5 de dano por nível** em todos os socos (a luva dá muitos golpes, então um bônus fixo pequeno já pesa). Mesa e aldeões.

#### Combo: Barragem

**Definido:** 7/7, interrompível. Perk: o próximo ataque que acertar solta uma barragem de golpes no inimigo.

*Proposta:*

- Barragem: **8 socos em 1 s**, cada um com **30% do dano** de um soco, ignorando i-frames. O alvo fica lento durante a barragem (não consegue fugir no meio).
- Perk dura **10 s** ou até a barragem; RT **40 s**.

#### Finisher

| Cena | Ticks | Câmera | O que acontece |
|---|---|---|---|
| 1 | 0–30 | Câmera lenta, orbitando os dois | O jogador solta uma barragem de socos em vários pontos do corpo do inimigo (faísca de impacto a cada 3 ticks) |
| 2 | 30–44 | Close no jogador | O jogador prepara o golpe final |
| 3 *(proposta)* | 44–64 | Lateral, aberta | Soco na cara do inimigo (morte em 46): quadro branco + cores invertidas (o efeito do parry), e o inimigo voa ~6 blocos para trás e cai (reaproveita o "arremessado" do machado) |

- Animações PAC: `glove_jab_left`, `glove_jab_right`, `glove_heavy`, `finisher_glove_barrage`, `finisher_glove_final`.

---

## 2. Duplas (combos entre armas)

**Definido:** combinar armas como espada + escudo, machado + escudo, espada + tridente, lança + mace.
**Definido (27/11):** as duplas não precisam ser só mão principal + secundária; também podem ser **trocas rápidas** entre armas da hotbar (como lança → mace), inspiradas no *attribute swapping* do PvP vanilla. As duplas precisam ser equilibradas em **eficiência, agressividade e defesa**.

O mod já tem uma dupla: duas espadas = **Dual Wielding**, com combo próprio.

### 2.1 Pesquisa: o que é o attribute swapping

- **O bug:** se o jogador troca de slot da hotbar **no mesmo tick** do ataque, o golpe usa o **dano e os atributos do item novo**, mas a **recarga (barra de ataque) do item antigo**. É um comportamento antigo do vanilla, registrado como **MC-28289**.
- **Técnicas que a comunidade usa:**

| Técnica | Como funciona | O que ganha |
|---|---|---|
| **Breach swap** | Golpe de espada/machado e troca para um mace com **Breach** no mesmo tick | Dano e redução de armadura do mace com a recarga rápida da espada |
| **Stun slam** | O machado desativa o escudo e o mace bate logo em seguida | O golpe de mace entra no inimigo que estava defendendo |
| **Lunge swap** | O **Lunge** da lança dá o impulso e troca para outra arma | Movimento do lunge com o dano da outra arma |
| **Reach swap** | Usa o alcance da lança com outra arma | Mais alcance |

- **Situação:** é polêmico. Servidores Paper bloqueiam por padrão, existem mods que restauram e mods que bloqueiam, e muita gente usa **macros** (mods de troca automática, que vários servidores banem). Segundo a página de um mod (não confirmado em fonte oficial), o Mojang removeu sem querer na pre-release 2 da 26.2, voltou atrás no snapshot seguinte e disse que vai corrigir "do jeito certo" mais tarde.

**Conclusão para o mod:** a técnica é divertida e dá espaço para habilidade, mas, do jeito que está, é **frágil** (pode sumir numa atualização), **injusta** (1 tick de janela favorece macros) e **invisível** (o inimigo não tem como reagir). A proposta é transformar isso numa mecânica **oficial do mod**, com janela que um humano consegue fazer, efeito definido e um sinal visível que dá contra-jogo.

Fontes: [Auto-Attribute Swap (CurseForge)](https://www.curseforge.com/minecraft/mc-mods/auto-attibute-swap), [Paper Attribute Swap Fix (Modrinth)](https://modrinth.com/plugin/paper-attribute-swap-fix), [Attribute Swap Fix (CurseForge)](https://www.curseforge.com/minecraft/mc-mods/attribute-swap-fix), [Feedback: "Keep Attribute Swapping and Other Skill Based PvP Mechanics"](https://feedback.minecraft.net/hc/en-us/community/posts/46293945773965-Keep-Attribute-Swapping-and-Other-Skill-Based-PvP-Mechanics), [Auto stun slam (CurseForge)](https://www.curseforge.com/minecraft/mc-mods/auto-stun-slam).

### 2.2 Dois tipos de dupla

| | **Empunhadura** | **Troca** |
|---|---|---|
| Como monta | Uma arma em cada mão, ao mesmo tempo | Duas armas na hotbar; usa uma e troca para a outra logo depois |
| Exemplo | Espada + Escudo, duas espadas | Lança → Mace, Machado → Mace |
| Ordem | Não importa | **Importa**: A **abre**, B **fecha** |
| Combo próprio | **Sim**, substitui o da arma principal (como o Dual Wielding) | **Não**: o golpe de troca soma **+2** no combo da arma B |
| Ritmo | Estilo de luta contínuo | Um golpe de efeito de vez em quando, com RT |

As duas coisas convivem: dá para segurar Machado + Escudo (empunhadura) e ainda trocar do machado para o mace (troca). Isso cria **loadouts** sem precisar de menu.

### 2.3 Regras da Troca Rápida *(proposta)*

1. **Abertura:** a arma A faz a ação que abre a troca (cada par tem a sua: um golpe com carga cheia, um Lunge, um Pull...).
2. **Janela:** a partir da abertura, o jogador tem **N ticks** para trocar para a arma B (qualquer slot: número, rolagem do mouse ou `F`) **e acertar** com ela. Padrão de **6 ticks (0,3 s)** para corpo a corpo; maior quando a abertura tem deslocamento (gancho, puxão).
3. **Carga herdada:** o golpe de B usa a **carga do ataque de A**, porque o mod não zera a barra na troca dentro da janela. É o attribute swap, agora de propósito.
4. **Efeito de troca:** cada par tem um efeito próprio, com **RT** (de 4 a 20 s). Durante o RT, a carga herdada continua valendo, mas o efeito não sai, os i-frames da abertura continuam valendo e não há bônus de combo.
5. **Sinal:** toda troca com efeito toca um som próprio (`swap.<par>`) e solta faíscas da cor do par. O inimigo **vê e ouve**, então pode dar **parry** (a janela do parry, 0,3 s, cabe na reação). Isso é o contra-jogo.
6. **Um efeito por vez:** só uma troca com efeito a cada **1 s**. Dá para encadear (Machado → Mace → ...), mas não tudo no mesmo instante.
7. **Funciona em PvE** e conta para os finishers: se o perk da arma B está ativo e o alvo está abaixo de 20%, o golpe de troca dispara o finisher de B.

**Config do servidor:** `vanillaAttributeSwap`:

- `REPLACE` (*padrão proposto*): nos pares da tabela vale a regra do mod; fora deles, o swap de 1 tick do vanilla é bloqueado (como no Paper).
- `VANILLA`: deixa o vanilla como está, e as trocas do mod funcionam por cima.
- `BLOCK`: sem carga herdada nenhuma; só os efeitos de troca.

**Notas técnicas:**

- Não precisa de pacote novo: a troca de slot já chega ao servidor pelo vanilla, que dispara o evento de mudança de equipamento.
- **O Lunge precisa mudar:** hoje ele só conta se a lança na mão for o **mesmo item do tick anterior** ([SpearMechanics.java:72](../src/main/java/com/betterpvp/combat/SpearMechanics.java:72)). Um Lunge seguido de troca no mesmo tick não seria reconhecido. O Meteoro e o Alcance precisam que o servidor lembre "teve Lunge" mesmo se o item mudou logo depois.
- A janela de 6 ticks deixa a técnica possível para qualquer jogador, então macros perdem quase toda a vantagem.

### 2.4 Como equilibrar

Cada dupla recebe uma nota de 1 a 5 em três eixos:

| Eixo | O que mede |
|---|---|
| **Eficiência** (Ef) | Dano sustentado e consistência: quanto você tira ao longo da luta sem precisar de preparo |
| **Agressividade** (Ag) | Burst, pressão e iniciativa: quanto dano numa janela curta e quanto o inimigo é forçado a reagir |
| **Defesa** (Df) | Quanto a dupla te protege: bloqueio, parry, fuga, controle que impede o inimigo de agir |

**Orçamento:**

- Dupla de **empunhadura**: **10 pontos**.
- Dupla de **troca**: **8 pontos**, porque a mão secundária fica livre para um escudo ou um totem. Os 2 pontos que faltam vêm do que o jogador puser lá.

**Triângulo geral:** **Agressiva > Eficiente > Defensiva > Agressiva**.

- O burst da agressiva mata antes que o dano constante da eficiente se acumule.
- A eficiente vence a defensiva no cansaço: muitos golpes, sangramento, quebra de guarda aos poucos.
- A defensiva pune a agressiva, porque golpes grandes são previsíveis (bloqueio, parry, contra-ataque).
- Algumas duplas são **especialistas** que furam o triângulo (ex.: Quebra-Guarda é agressiva feita para vencer defensivas). Essas pagam com um **RT longo** e uma **preparação** obrigatória.

### 2.5 Quem combina com quem

Linhas = arma que **abre** (ou mão principal); colunas = arma que **fecha** (ou mão secundária). **E** = empunhadura, **T** = troca.

| | Espada | Adaga | Escudo | Mace | Lança | Machado |
|---|---|---|---|---|---|---|
| **Espada** | Dual Wielding (E) ✅ já existe | Main-gauche (E) | Guardião (E) | Ruptura (T) | — | — |
| **Machado** | — | — | Muralha (E) | Quebra-Guarda (T) | — | — |
| **Lança** | Alcance (T) | — | — | Meteoro (T) | — | — |
| **Tridente** | Arpão (T) | — | — | — | — | — |
| **Besta** | — | — | — | — | — | Abordagem (T) |
| **Mace** | — | — | ❌ | — | Âncora (T) | — |
| **Foice** | — | Ceifa (T) | — | — | — | — |
| **Luva** | — | — | Brigão (E) | — | — | — |
| **Adaga** | — | Gêmeas (E) | — | — | — | — |

**Fora de propósito (sem bônus de dupla):**

- **Mace + Escudo** ❌: o maior burst do jogo com a maior defesa ao mesmo tempo, sem fraqueza nenhuma. O vanilla continua permitindo segurar os dois, mas o mod não dá bônus.
- **Armas especiais** (§4): já são completas sozinhas, sem duplas.
- **Arco**: já tem dois combos. Uma troca Arco → Espada fica em aberto (§7).

### 2.6 Duplas de empunhadura (10 pontos)

| Dupla | Ef | Ag | Df | Arquétipo | Sinergia | Combo | Perk | Duração | RT |
|---|---|---|---|---|---|---|---|---|---|
| **Dual Wielding** (Espada + Espada) ✅ | ●●●●● | ●●●● | ● | Eficiente | Já existe: alterna as mãos, +25% de velocidade | 7, interrompível | Estilo 1.8 | 5 s | 60 s |
| **Guardião** (Espada + Escudo) | ●●● | ●● | ●●●●● | Defensiva | A estocada **ou o ataque normal** até 0,5 s depois de bloquear vira **contra-ataque**: crítico; a estocada sem cooldown, o ataque normal com carga cheia | 4 contra-ataques, interrompível | Golpes corpo a corpo bloqueados devolvem **30% do dano** | 10 s | 40 s |
| **Muralha** (Machado + Escudo) | ●● | ●●●● | ●●●● | Defensiva/Agressiva | **Postura firme:** carregando o Heavy Attack com o escudo levantado, não sofre repulsão *(mudado na implementação: carregar bloqueando já era permitido para todos)* | 3 Heavy Attacks carregados bloqueando, não interrompível | **Investida de escudo:** soltar o Heavy Attack bloqueando te leva ~3 blocos para frente, empurra e desativa o escudo de quem estiver no caminho | 10 s | 40 s |
| **Main-gauche** (Espada + Adaga) | ●●● | ●●●● | ●●● | Furtiva | A adaga na secundária carrega a furtividade e dá o Backstabbing aos golpes nas costas. **Finta:** ataque de espada com carga cheia + estocada no mesmo alvo em 1,5 s = golpe nas costas que passa pelo escudo *(refeita: a versão do parry era difícil demais)* | 4 Fintas, não interrompível | **Passo das Sombras:** cada Finta te deixa invisível por 2 s, sem agachar; o próximo ataque é Emboscada | 10 s | 45 s |
| **Gêmeas** (Adaga + Adaga) | ●●●● | ●●●●● | ● | Agressiva | Alterna as mãos; a furtividade carrega em 2 s | 5 golpes nas costas, interrompível | Golpes nas costas aplicam Sangramento | 10 s | 45 s |
| **Brigão** (Luva + Escudo) | ●●●● | ●● | ●●●● | Eficiente/Defensiva | Bloquear um golpe deixa o próximo Soco Pesado sem cooldown | 5 Socos Pesados depois de bloquear, interrompível | O Soco Pesado atravessa a defesa e desativa o escudo do alvo por 3 s | 10 s | 40 s |

> **Mudança:** a antiga dupla "Gladiador" (Espada + Tridente na mão secundária) virou a troca **Arpão** (§2.7). Com Lealdade o tridente sai da mão quando é arremessado, então a troca acontece sozinha e não precisa de `Shift` + botão direito.

### 2.7 Duplas de troca (8 pontos)

| Troca (A → B) | Ef | Ag | Df | Abertura (A) | Janela | Efeito do golpe de B | RT | Forte contra | Fraco contra |
|---|---|---|---|---|---|---|---|---|---|
| **Ruptura** (Espada → Mace) | ●● | ●●●●● | ● | Golpe de espada com carga cheia | 6 ticks | O mace ignora **30% da armadura** (como Breach II, sem precisar do encantamento); o smash precisa de ≥1,5 bloco de queda e respeita o teto de dano | 10 s | Tanques de netherite | Guardião, parry |
| **Quebra-Guarda** (Machado → Mace) | ● | ●●●●● | ●● | Golpe de machado que desativa um escudo (ou Heavy Attack que acerta) | 8 ticks | **Atordoa 1 s** (sem pular, sem bloquear) e o escudo fica desativado +2 s | 15 s | Guardião, Muralha, Brigão | Dual Wielding, Gêmeas (sem escudo do outro lado, sobra só um golpe de mace) |
| **Meteoro** (Lança → Mace) | ● | ●●●●● | ●● | **Lunge** | 10 ticks | A velocidade do lunge conta como até **4 blocos de queda**; o impacto solta a onda de impacto da corrente | 12 s | Arqueiros, grupos (fecha a distância) | Guardião, parry |
| **Alcance** (Lança → Espada) | ●●●● | ●● | ●● | Estocada de lança | 6 ticks | O golpe de espada usa o **alcance da lança** | 4 s | Quem tenta chegar perto (Gêmeas, Brigão) | Meteoro, arqueiros |
| **Arpão** (Tridente → Espada) | ●●● | ●● | ●●● | **Pull** puxa o alvo (o tridente fica fora da mão enquanto volta) | 20 ticks depois de o alvo chegar | O alvo fica **atordoado 0,75 s** e o golpe é crítico | 15 s | Arqueiros, besteiros | Muralha (o escudo bloqueia o tridente, então não há puxão) |
| **Abordagem** (Besta → Machado) | ● | ●●●● | ●●● | Chegada do **Grappling Hook** | 10 ticks depois de chegar | O golpe de machado sai como **Heavy Attack com carga cheia**, sem carregar | 20 s | Arqueiros em posição alta | Parry, Alcance |
| **Âncora** (Mace → Lança) | ● | ●●●● | ●●● | Impacto da **corrente** te empurrando | 15 ticks | **Firmar** a lança logo depois usa a velocidade do empurrão (dano por velocidade alto), sem precisar de elytra | 15 s | Alvos parados a média distância | Alcance |
| **Ceifa** (Foice → Adaga) | ●●●● | ●●● | ● | **Uppercut** que acerta | 12 ticks (o alvo no ar) | O alvo no ar **não bloqueia** e o golpe conta como **nas costas** (Backstabbing e combo da adaga) | 10 s | Defensivas | Agressivas |

**Somas:** todas as duplas de empunhadura somam 10 e todas as de troca somam 8.

### 2.8 Ordem de implementação das duplas

| Fase | O que entra | Por quê |
|---|---|---|
| **1. Base da Troca Rápida** | Janela, carga herdada, RT, sinal (som + faísca), config `vanillaAttributeSwap`, HUD da troca | Todas as trocas dependem disso |
| **2. Trocas com armas que já existem** | Ruptura, Quebra-Guarda, Meteoro, Alcance, Arpão | Usam armas e mecânicas prontas; Ruptura, Quebra-Guarda e Meteoro já são técnicas conhecidas dos jogadores |
| **3. Empunhaduras com armas que já existem** | Guardião, Muralha | Mexem no escudo e no Heavy Attack, que já existem |
| **4. Trocas de mobilidade** | Abordagem, Âncora | Dependem do Grappling Hook e da corrente do mace, mais difíceis de acertar a janela |
| **5. Duplas das armas novas** | Main-gauche, Gêmeas, Brigão, Ceifa | Só depois da adaga, da foice e da luva |

---

## 3. BackSlot

**Definido:** colocar a arma nas costas.

*Proposta: fazer em duas fases.*

### Fase 1 — Só visual

- As armas que estão na hotbar mas **não estão na mão** aparecem no corpo:
  - **Costas** (até 2, cruzadas em X): machado, mace, tridente, lança, foice, arco, besta e armas especiais.
  - **Cintura**: espada e adaga.
  - **Escudo**: nas costas, por cima das armas.
- Prioridade quando há mais armas do que lugares: arma especial > arma com encantamento > melhor material.
- **Rede:** os outros clientes **não sabem** o que tem na sua hotbar (o vanilla só sincroniza o que está nas mãos e a armadura). Por isso o servidor manda um pacote pequeno com os itens das costas para quem está vendo o jogador, só quando eles mudam.
- Desloca as armas quando o jogador usa elytra/capa, para não atravessar o modelo.
- Config do cliente: mostrar nas costas / só as minhas / desligado.

### Fase 2 — Funcional (opcional)

- Um **slot extra nas costas** (salvo no jogador, como os outros dados do mod), visível no inventário.
- Tecla nova (*proposta:* `X`): troca a mão principal com o slot das costas, com uma animação de sacar de 0,3 s.
- **Saque rápido:** o primeiro golpe em até 1 s depois de sacar dá **+25% de dano**. Recompensa quem troca de arma no meio da luta.
- As **armas especiais de duas mãos** só cabem na mão ou no slot das costas (não na hotbar), o que deixa claro que são diferentes.
- Ao morrer, o item das costas cai como os outros.

---

## 4. Armas especiais (One of a kind)

**Definido:** itens únicos com features e habilidades especiais.

### 4.1 Regras gerais *(proposta)*

- **Uma por mundo.** O servidor guarda quem existe e onde. Se a arma for destruída (lava, void, sumir no chão), ela volta para o lugar de origem depois de um tempo.
- **Não dá para fabricar.** Não quebra e não aceita encantamentos: já vem com os próprios.
- **Sempre cai ao morrer** (mesmo com `keepInventory`) e não entra em baú de ender nem em shulker. A graça no servidor é a arma **circular**: quem mata o portador fica com ela.
- Aviso no chat quando alguém pega uma arma especial ("Fulano agora empunha a Ceifadora").
- **Duas mãos:** a mão secundária precisa estar vazia; senão as habilidades desligam e o jogador fica lento.
- Cada uma tem **uma passiva**, **uma ativa** e **um finisher próprio**. A ativa usa a tecla `G` (a mesma do Heavy Attack), então não há tecla nova.
- Todas têm config para desligar.

### 4.2 Machado grande de duas mãos — *"Rompe-Terra"*

|                     |                                                                                                                                                                   |
| ------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Passiva**         | Ignora 25% da armadura do alvo. Não sofre repulsão enquanto carrega um golpe.                                                                                     |
| **Ativa (**`G`**)** | O Heavy Attack vira **Terremoto**: bate no chão e acerta todos num raio de 3 blocos, jogando-os para cima. Com carga cheia, desativa os escudos de todos na área. |
| **Custo**           | −15% de velocidade enquanto está na mão; o Dash tem o dobro do cooldown.                                                                                          |
| **Origem**          | Recompensa da última onda de uma **invasão ameaçadora** (Ominous Raid).                                                                                           |
| **Finisher**        | Golpe vertical de cima que racha o chão; o inimigo é esmagado na rachadura.                                                                                       |

### 4.3 Espada longa de duas mãos — *"Lâmina do Abismo"*

Inspirada no estilo do Guts, mas **com nome e visual próprios**. Copiar o nome ou o desenho exato da Dragonslayer pode dar problema de direitos autorais se o mod for publicado.

|                     |                                                                                                                                         |
| ------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| **Passiva**         | Varredura enorme (arco de 180°, 3,5 blocos). Quanto menos vida o jogador tem, mais dano ele causa (até +50% com 10% de vida).           |
| **Ativa (**`G`**)** | **Fúria** por 10 s: +30% de dano, sem repulsão, 15% de roubo de vida. Quando acaba: Fraqueza e Lentidão por 8 s, e gasta bastante fome. |
| **Custo**           | Ataque muito lento (0,7) e não dá para usar a Estocada.                                                                                 |
| **Origem**          | Drop garantido da primeira vez que alguém mata o **Wither** no mundo.                                                                   |
| **Finisher**        | Um único corte horizontal giratório que lança o inimigo longe; a câmera congela no meio do corte.                                       |

### 4.4 Tridente de Sangue

|                     |                                                                                                                                                    |
| ------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Passiva**         | Todo acerto aplica **Sangramento** (§0). Cura o jogador em 25% do dano causado em alvos que estão sangrando. Já vem com Lealdade e Pull embutidos. |
| **Ativa (**`G`**)** | **Maré de Sangue:** um Riptide que funciona **em qualquer lugar**, sem água nem chuva, pagando 2 corações.                                         |
| **Custo**           | Não cura com a passiva se o jogador estiver com menos de 3 corações (para não virar imortalidade).                                                 |
| **Origem**          | Drop da primeira vez que alguém mata um **Guardião Ancião**.                                                                                       |
| **Finisher**        | Crava o tridente, o sangue sobe em espiral pela haste e o jogador se cura com ele.                                                                 |

### 4.5 Ceifadora — *"Grim Reaper"* (foice com um olho no centro)

|                     |                                                                                                                                                                                                     |
| ------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Passiva**         | O finisher libera com **35%** de vida (em vez de 20%). Inimigos com pouca vida brilham através das paredes, só para o portador. O olho da foice (textura animada) **segue o inimigo mais próximo**. |
| **Ativa (**`G`**)** | **Ceifar:** teleporta para as costas de um alvo marcado para finisher (até 12 blocos) e o finaliza na hora.                                                                                         |
| **Recompensa**      | Cada finisher com ela dá 1 coração de absorção (máx. 5).                                                                                                                                            |
| **Custo**           | Fora de combate, o portador perde XP aos poucos ("a foice tem fome").                                                                                                                               |
| **Origem**          | Altar gerado uma vez numa **Cidade Antiga**.                                                                                                                                                        |
| **Finisher**        | O olho abre, a tela fica preto e branco, e uma silhueta do ceifador aparece atrás do inimigo junto com o jogador.                                                                                   |

---

## 5. Ideias novas

Esforço: **P** = pequeno (poucos dias), **M** = médio, **G** = grande.

### Combate

| Ideia | O que é | Esforço |
|---|---|---|
| **Riposte** | Depois de um parry certo, o primeiro golpe no atacante travado é crítico garantido. Hoje o parry trava o atacante, mas não recompensa o golpe seguinte. | P |
| **Peso da armadura** | Couro/malha: Dash e Slide recarregam 25% mais rápido. Netherite: 25% mais devagar. Dá motivo para usar armaduras leves no PvP. | P |
| **Medidor de estilo** | Uma nota de D até S perto do combo que sobe quando você **varia** as mecânicas (estocada → dash → uppercut → parry) e cai quando repete o mesmo golpe. Só visual no começo; depois pode dar um bônus pequeno. | M |
| **Finishers do ambiente** | Se o alvo estiver perto de uma parede, de um precipício ou da água, sai um finisher diferente (bate a cabeça na parede, empurra do penhasco, afoga). Funciona com qualquer arma. | G |

### Movimentação

| Ideia | O que é | Esforço |
|---|---|---|
| **Wall jump** | Pular encostado numa parede, no ar, te joga para o lado oposto. Uma vez por parede. | M |
| **Escalar bordas** | Segurar o pulo perto de uma borda de 2 blocos sobe nela. | M |
| Encantamento **Parkour** (botas) | Melhora o wall jump e a escalada. | P |

### Itens e encantamentos

| Ideia | O que é | Esforço |
|---|---|---|
| **Bandagem** | Consumível (papel + lã): cura o Sangramento e 2 corações em 2 s, parado. Dá resposta para quem leva sangramento. | P |
| **Bomba de fumaça** | Arremessável: nuvem que dá Cegueira por 3 s e faz mobs perderem o alvo. Combina com a adaga. | M |
| **Silencioso** (botas, I) | Tira o som dos passos. Combina com a furtividade da adaga. Obtenção: Cidades Antigas. | P |
| **Ricochete** (tridente, I–II) | O tridente arremessado quica para mais um alvo próximo. | M |

### PvE

| Ideia | O que é | Esforço |
|---|---|---|
| **Boneco de treino** | Entidade colocável que mostra o dano de cada golpe, o combo e se o golpe foi nas costas/crítico. Ajuda os jogadores **e** acelera muito testar as armas novas. | P–M |
| **Mobs que usam as mecânicas** | Vindicador dá parry de vez em quando, Piglin Bruto usa Heavy Attack, Esqueleto dá dash para trás. Faz o PvE treinar o que o jogador vai encontrar no PvP. | M–G |

### Servidor / PvP

| Ideia | O que é | Esforço |
|---|---|---|
| **Kill feed** | No chat ou num canto da tela: "Fulano finalizou Ciclano com a Ceifadora". | P |
| **Duelos** (`/duel`) | Desafiar outro jogador: contagem regressiva, melhor de 3, inventário devolvido no fim. | G |
| **Caçada** | Quem segura uma arma especial aparece com um marcador para os outros jogadores de tempos em tempos. Combina com as armas circulando. | P |

---

## 6. Ordem sugerida

**Definido (27/11):** três atualizações, nesta ordem. Cada uma tem o seu arquivo com etapas, config e testes:

| Versão | Arquivo | O que entra |
|---|---|---|
| **v0.2.0** | [Duplas e Trocas Rápidas](atualizacoes/v0.2.0_Duplas_e_Trocas_Rapidas.md) | Base da Troca Rápida, boneco de treino, correção do Lunge, 7 trocas com armas que já existem, Guardião, Muralha, Riposte, BackSlot Fase 1 |
| **v0.3.0** | [Armas novas](atualizacoes/v0.3.0_Armas_Novas.md) | Itens próprios, Adaga, Foice, Luva, Sangramento, Bandagem, Silencioso, e as duplas Main-gauche, Gêmeas, Brigão e Ceifa |
| **v0.4.0** | [Armas especiais](atualizacoes/v0.4.0_Armas_Especiais.md) | Ceifadora, Tridente de Sangue, Rompe-Terra, Lâmina do Abismo e Coroa, cada um feito no ritual do seu altar (estruturas raras); caem ao morrer e avisos no chat. A "uma por mundo" e a Caçada saíram na revisão |
| **v1.1.0** | [Battle Gadgets](atualizacoes/v1.1.0_Battle_Gadgets.md) | Bússola do Altar, Bolsas de Tinta (normal e brilhante), Novelo de Teia, Dardos de Sílex, Estilhaços de Espeleotema, Revestimentos de Lâmina, Frasco de Mel, Pedra de Amolar e Bolsa de Combate, tudo com materiais vanilla. A Bomba de fumaça virou a Bolsa de Tinta |
| **v1.2.0** | [Samurais e Ninjas](atualizacoes/v1.2.0_Samurai_and_Ninjas.md) | Rascunho. Katana, Bastão, Kunai, Shuriken, papéis, o encantamento Aumentar, a Torre do Vento, a Katana Atômica e o livro-guia em `/projectweaponry guide` |

**Ainda sem versão** (§5): Peso da armadura, Medidor de estilo, Finishers do ambiente, Wall jump, Escalar bordas, Parkour, Ricochete, Mobs que usam as mecânicas, Kill feed, Duelos.

---

## 7. Pontos em aberto

| # | Pergunta | Minha sugestão |
|---|---|---|
| 1 | "Metade da vida" da adaga é da vida atual ou da máxima? | Atual: nunca mata sozinho, o finisher é quem mata |
| 2 | Armas novas em todos os materiais ou só alguns? | Todos, igual à espada (dá mais trabalho de textura) |
| 3 | A luva é um item para o par ou uma luva por mão? | Um item para o par |
| 4 | Duplas de empunhadura substituem o combo da arma principal? | Sim, como o Dual Wielding |
| 5 | BackSlot: só visual ou também slot extra? | Começar só visual |
| 6 | Armas especiais: uma por mundo ou uma por jogador? | Uma por mundo (gera disputa no servidor) |
| 7 | Armas especiais sempre caem ao morrer? | Sim, mesmo com `keepInventory` |
| 8 | Sangue: partículas vermelhas ligadas por padrão? | Sim, com opção no cliente para desligar |
| 9 | Swap de 1 tick do vanilla: substituir, deixar ou bloquear (`vanillaAttributeSwap`)? | `REPLACE`: as técnicas conhecidas continuam existindo, agora com janela humana |
| 10 | Janela padrão da troca corpo a corpo | 6 ticks (0,3 s), ajustar com o boneco de treino |
| 11 | A carga herdada vale sempre nos pares, ou só quando o efeito de troca está fora do RT? | Sempre: preserva a técnica; só o efeito tem RT |
| 12 | Trocas têm combo próprio? | Não: somam +2 no combo da arma que fecha, para não encher o HUD |
| 13 | Existe uma troca Arco → Espada? | Deixar para depois; o arco já tem dois combos |
