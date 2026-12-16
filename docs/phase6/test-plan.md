# Test plan

## 1. Unit / regression

Reuse tools/rune-gameplay/RuneStatTest.java and tools/rune-datagen/RuneGoldenTest.java. Test actual production methods,
not duplicated formulas. Use epsilon 1e-4 for float comparisons. Check registry size before the existing synthetic
might_test registration. Preserve original HTML golden baseline.

## 2. GameTest

Reuse player setup from RunePickupGameTests and cooldown setup from OnHitGameTests; private helpers cannot be called
directly. Use isolated fixtures and clean up players. For Momentum and Renewal, construct a valid dungeon room with
COMBAT state and tagged mobs; a generic empty template is insufficient. Avoid shared dungeon state between parallel
tests.

| Proposed test               | Expected behavior                               |
|-----------------------------|-------------------------------------------------|
| starterRuneCount            | 16 unique definitions                           |
| statModifierIsIdempotent    | 100 refreshes do not duplicate modifiers        |
| guardReducesDamage          | 10 -> 9.2 at LivingHurt stage                   |
| lastStandHealthThreshold    | 29.9% active, 30% and 30.1% inactive            |
| executionHealthThreshold    | 24.9% active, 25% and 25.1% inactive            |
| momentumStackLimit          | 0 through 5, sixth hit +25%                     |
| momentumRejectsInvalidHit   | no stack from uncharged, immune or indirect hit |
| momentumResetsOnRoomClear   | zero after clear                                |
| momentumIsPerPlayer         | independent stacks                              |
| harvestHealsOnKill          | +2 HP on eligible kill                          |
| renewalTriggersOnce         | +10% max HP once per combat room                |
| breathIncreasesRegeneration | 4 -> 4.8 per second                             |
| flowIncreasesRegeneration   | 1 -> 1.2 per second                             |
| efficiencyReducesCost       | 2 -> 1.7                                        |
| removeRuneRestoresValue     | no stale modifiers or stack                     |

Use real attacks through CombatEvent to test on-hit validity. Directly calling onValidHit only tests its callback. Check
damage before armor separately from final HP loss. Check regen after existing delays (20 ticks stamina, 60 ticks mana).

## 3. Outstanding fixes

- RuneEffects.java: onKill/applyHealing — generalize amount + maxHP * percent, restrict Harvest to eligible dungeon mobs
  if following Phase 3 proposal.
- RoomCombat.java: clear — guard COMBAT -> CLEARED transition; invoke Renewal once for eligible living players in room.
  Preserve rewards, gates, synchronization.
- RuneEffects.java: getStacks/onValidHit and login/logout/respawn/dimension/death — reset and validate combat identity.
  RoomCombat enter/clear must own session lifecycle. PlayerRunes.remove must discard removed rune stack. Handle leaving
  room, teleport, dungeon recreation (including same seed). Session ID implementation is not yet verified; proposed
  identity includes generation, room and combat sequence. Reuse existing room tick only for active stack state.
- assets/susu609/lang/en_us.json and vi_vn.json: merge description keys from Phase 1 V2; lang_fragments alone is not
  loaded by vanilla localization.
- RuneTextureProvider.generate: extend composite rendering only if Might visual test passes; optional visual decision.

## 4. Release gate

Compile, DataGen, GameTest, standalone tests, manual gameplay and multiplayer regression must pass. Do not count source
inspection as a passing test. No production changes or test execution are included in this archive.
