# Gerador das animações do jogador

Quase todos os JSONs de `src/main/resources/assets/betterpvp/player_animations/` são gerados por
estes scripts a partir de poses-chave. Edite as poses aqui e gere de novo; não edite os JSONs à mão.

| Script | Animações |
|---|---|
| `stab.py` | `stab` |
| `sword.py` | `parry`, `heavy_charge`, `heavy_swing`, `finisher_stance`, `finisher_ready`, `finisher_leap` |
| `stab_finisher.py` | `finisher_stab_walk`, `finisher_stab_plunge`, `finisher_stab_pull` |
| `spear.py` | `finisher_spear_charge`, `finisher_spear_thrust`, `finisher_spear_pose` |
| `dual.py` | `finisher_dual_ready`, `finisher_dual_barrage`, `finisher_dual_cross`, `finisher_dual_end` (os tempos dos golpes da barragem precisam bater com `DualFinisherTimeline.HITS`) |
| `axe_mace.py` | `finisher_axe_crouch`, `finisher_axe_raise`, `finisher_axe_slam`, `finisher_mace_fall`, `finisher_mace_raise` |
| `duo.py` | `finisher_guardian_guard`, `finisher_guardian_bash`, `finisher_guardian_riposte`, `finisher_bulwark_charge`, `finisher_bulwark_raise`, `finisher_bulwark_chop` (os tempos precisam bater com `GuardianFinisherTimeline` e `BulwarkFinisherTimeline`) |
| `dagger.py` | `dagger_stealth` (pose da furtividade; só braços e item, o agachar fica com o vanilla) |
| `scythe.py` | `scythe_uppercut`, `finisher_scythe_lift`, `finisher_scythe_slam` (os tempos precisam bater com `ScytheFinisherTimeline`) |
| `glove.py` | `glove_heavy`, `finisher_glove_barrage`, `finisher_glove_final` (os jabs usam o balanço vanilla de cada braço; os tempos do finisher batem com `GloveFinisherTimeline`) |
| `abyss_blade.py` | `abyss_blade_hold`, `abyss_blade_swing`, `abyss_blade_guard` (camada própria, abaixo da principal: ver `AbyssBladeClient`); `abyss_blade_charge`, `abyss_blade_spin` (Giro) e `abyss_blade_fury` (começo da Fúria), na camada principal |
| `earthbreaker.py` | `earthbreaker_hold`, `earthbreaker_swing` (camada de duas mãos, a mesma da Lâmina); `earthbreaker_charge` e `earthbreaker_quake` (Terremoto), na camada principal |
| `ranged.py` | `finisher_bow_draw`, `finisher_trident_pull`, `finisher_trident_letgo`, `finisher_trident_catch` |
| `samurai.py` | `katana_slash`, `atomic_slash`, `atomic_return` (Corte Duplo), `staff_sweep`; `finisher_katana_through`, `finisher_katana_wait`, `finisher_katana_sheathe`, `finisher_staff_strikes`, `finisher_staff_sweep` (os tempos batem com `KatanaFinisherTimeline` e `StaffFinisherTimeline`; a katana usa o rig da espada, o cajado o da lança) |
| `trim.py` | `trim_cast` (conjurar um trim; só braços, itens e tronco, por cima de qualquer coisa na mão) |

Feitos à mão (não gerados): `finisher_crossbow_aim`, `finisher_crossbow_reload` e `slide`.

```
python -I tools/animations/spear.py src/main/resources/assets/betterpvp/player_animations
python -I tools/animations/spear.py -                      # só relatório + prévias
python -I tools/animations/sword.py - parry heavy_swing    # só algumas animações
python -I tools/animations/overview.py                     # previews/overview.png com tudo
python -I tools/animations/review.py <pasta> [nome ...]    # renderiza JSONs existentes
```

Precisa de `numpy`. As prévias vão para `previews/`. Para cada animação, o script também imprime
um relatório: para onde a arma aponta, quanto a empunhadura fica fora do punho e se os pés afundam
no chão.

## Como funciona

- `rig.py` reproduz como o vanilla + Player Animation Core posicionam o modelo e o item na mão
  (espada, machado, mace, lança, adaga, a Lâmina do Abismo e o Rompe-Terra, com os transforms de display de terceira pessoa de cada um).
  A adaga usa pegada invertida: parada, a lâmina aponta para trás; o `blade` continua valendo
  0 = frente, 270 = baixo.
- `design.py` resolve atalhos nas poses:
  - `blade`/`left_blade`: ângulo da arma no plano do braço (0 = frente, 90 = cima, 180 = trás,
    270 = baixo). Calcula a rotação do item e a posição que mantém a empunhadura no punho.
  - `aim`: dada a posição da mão e a direção da arma, calcula braço e item juntos.
  - `grab`: põe a mão esquerda no cabo da arma da mão direita (lança, machado).

## Pegadinhas do PAC

- A rotação do `right_item` gira em volta de um ponto fora do punho: sem compensar a posição, a
  arma flutua até ~3,5 px longe da mão.
- Rotação Y/Z do item tem um bug (cada eixo só é aplicado se o *outro* for diferente de zero):
  use apenas X no item.
- A lança vanilla fica em pé na mão parada (o jogo gira o item ao usar); para apontá-la para a
  frente, o item precisa de ~+90° a mais que a espada. O `blade` já cuida disso.
- Em animações de gameplay (estocada, parry, heavy) não anime a `head`: ela trava o olhar.
