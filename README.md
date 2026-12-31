# Project Weaponry

Mod para Minecraft (NeoForge) que deixa o PvP e o PvE mais dinâmicos: novas ações para cada arma, Dash, Double Jump e Slide, encantamentos, combos, finishers em cutscene, parry, duplas de armas, armas especiais feitas em altares raros, gadgets de combate com materiais vanilla (dardos, novelo de teia, bolsas de tinta, estilhaços, revestimentos de lâmina, frasco de mel, pedra de amolar e a bolsa de combate), armas orientais (katana, bastão, kunai e shuriken) e uma habilidade para cada trim de armadura vanilla, com o conjunto completo (e combinações de trim e material com habilidades próprias). É **simples de entender e divertido de dominar**.

**Versão atual:** 1.4.0 · [Changelog](CHANGELOG.md) · [Documento de design](docs/DESIGN.md)

> Antes se chamava **Better PvP**. O ID do mod continua `betterpvp` (itens, blocos, encantamentos e configs), então mundos e configs antigos continuam funcionando.

## Requisitos

| | |
|---|---|
| Minecraft | 26.2 |
| NeoForge | 26.2.0.93 ou mais novo |
| [Player Animation Library](https://modrinth.com/mod/player-animation-library) | 1.2.10 ou mais novo (no cliente) |
| [Bendable Cuboids](https://modrinth.com/mod/bendable-cuboids) | 2.0.4 ou mais novo (no cliente) |
| Java | 25 |

O mod precisa estar no **cliente e no servidor**, na mesma versão.

## Desenvolvimento

```powershell
./gradlew runClient            # abre o jogo com o mod
./gradlew runGameTestServer    # roda todos os GameTests (pasta run/gametest)
./gradlew build                # gera o jar
```

O build fica **fora** da pasta do projeto, em `~/.gradle-builds/project-weaponry/`, porque o OneDrive atrapalha o Gradle (veja o `build.gradle`).

| Pasta | O que tem |
|---|---|
| `src/main/java/com/betterpvp/` | O código (combat, movement, combo, finisher, swap, altar, network, client...) |
| `src/main/resources/` | Assets, dados, worldgen dos altares, encantamentos, rituais |
| `tools/` | Scripts que geram animações, texturas, sons, receitas e estruturas |
| `docs/` | Design, ideias e o plano de cada versão |

## Versões

`MAJOR.MINOR.PATCH`:
- **1º número:** mudanças muito drásticas.
- **2º número:** novas features e implementações.
- **3º número:** correção de bugs e balanceamento.

As regras completas e o checklist de lançamento estão no [CHANGELOG](CHANGELOG.md).

## Licença

All Rights Reserved. Veja `TEMPLATE_LICENSE.txt` para a licença do template do NeoForge.
