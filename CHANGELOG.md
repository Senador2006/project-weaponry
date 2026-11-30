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
4. Gere o jar: `./gradlew build` (fica em `~/.gradle-builds/better-pvp/libs/`).
5. Faça o commit, a tag `vX.Y.Z` e o push (`git push --follow-tags`).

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
- Os altares do Ceifador e do Eco podem nascer selados dentro da rocha.
- Vários GameTests usam `makeMockServerPlayerInLevel`, que o NeoForge marcou para remoção.

---

## Versões de desenvolvimento (0.x)

- **0.4.0 — Armas especiais:** as 7 armas especiais, a Coroa, os altares e os rituais. [Plano](docs/atualizacoes/v0.4.0_Armas_Especiais.md)
- **0.3.0 — Armas novas:** adaga, foice, luva, Sangramento, Bandagem, o encantamento Silencioso e as duplas Main-gauche, Gêmeas, Brigão e Ceifa. [Plano](docs/atualizacoes/v0.3.0_Armas_Novas.md)
- **0.2.0 — Duplas e Trocas Rápidas:** a base da troca, o boneco de treino, Guardião, Muralha, Riposte e o BackSlot. [Plano](docs/atualizacoes/v0.2.0_Duplas_e_Trocas_Rapidas.md)
- **0.1.0 — Base:** movimentação, armas, encantamentos, combos, finishers e parry. [Design](docs/DESIGN.md)
