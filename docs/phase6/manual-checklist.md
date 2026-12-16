# Manual acceptance checklist

All tests initially NOT RUN. Baseline stats = 5; damage values at Rune stage.

| Rune       | Expected                       | Result  | Notes |
|------------|--------------------------------|---------|-------|
| Might      | STR 5 → 7                      | NOT RUN |       |
| Finesse    | DEX 5 → 7                      | NOT RUN |       |
| Vitality   | CON 5 → 7; max HP/stamina 28   | NOT RUN |       |
| Wisdom     | INT 5 → 7; mana regen 1.4/s    | NOT RUN |       |
| Celerity   | SPD 5 → 7; stamina regen 5.6/s | NOT RUN |       |
| Soul       | CHA 5 → 7; max mana 28         | NOT RUN |       |
| Fortune    | LCK 5 → 7                      | NOT RUN |       |
| Last Stand | 10 damage → 6 below 30% HP     | NOT RUN |       |
| Harvest    | +2 HP on eligible kill         | NOT RUN |       |
| Momentum   | 5 stacks; 10 → 12.5 damage     | NOT RUN |       |
| Execution  | 10 → 12 below 25% enemy HP     | NOT RUN |       |
| Guard      | 10 → 9.2 damage                | NOT RUN |       |
| Renewal    | 40 max HP → +4 HP on clear     | NOT RUN |       |
| Breath     | 4 → 4.8 stamina/s              | NOT RUN |       |
| Efficiency | 2 → 1.7 stamina cost           | NOT RUN |       |
| Flow       | 1 → 1.2 mana/s                 | NOT RUN |       |

## Regression

- [ ] Burn valid hit unchanged
- [ ] GraveKnight attack response unchanged
- [ ] Attack cooldown unchanged
- [ ] Immune target grants no stack
- [ ] Rune ownership survives login
- [ ] No duplicate modifiers after respawn
- [ ] Momentum resets on death
- [ ] Momentum resets on dimension change
- [ ] Momentum resets on leaving/changing room
- [ ] Momentum resets after rune removal
- [ ] Momentum resets after dungeon recreation
- [ ] Gate opens correctly
- [ ] Room reward never duplicates
- [ ] Renewal never repeats on room revisit
- [ ] Slime splitting does not clear early
- [ ] Co-op stack isolation
- [ ] Co-op pickup cooldown unchanged
- [ ] 16 core textures and models correct
- [ ] English tooltip keys resolve
- [ ] Vietnamese tooltip keys resolve
- [ ] Shop and inventory agree
- [ ] Pedestal render correct
- [ ] Dedicated server starts without client-only errors
- [ ] Guard + Last Stand: 10 → 5.52
- [ ] Momentum + Execution: 10 → 15
- [ ] Regen delay unchanged
- [ ] No healing beyond max HP
