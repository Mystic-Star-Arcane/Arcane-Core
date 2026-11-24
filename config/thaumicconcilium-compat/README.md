# Quicksilver elemental fire attacks

Thaumic Concilium's `EntityQuicksilverElemental.attackEntityFrom` rejects
non-fire damage when `quicksilverImmortality` is enabled, and reduces it to
0.1 otherwise. Vanilla Fire Aspect melee hits and burning arrow impacts keep
their ordinary attack damage sources, so the original gate rejects or reduces
their direct damage even though they ignite the target.

Arcane Core's optional late mixin extends only this entity's `isFireDamage`
check to include direct player/mob melee attacks with Fire Aspect and burning
`EntityArrow` projectiles, including dispenser arrows. The incoming amount and
original damage source are retained, preserving normal weapon/arrow modifiers,
damage events, armor calculations and attacker attribution. Existing fire
damage, crucible conversion and the handling of other attack types remain in
the original method. Shared `DamageSource` objects are never mutated.

The integration loads only with `thaumicconcilium` installed. The offline smoke
test exercises enchanted living attackers and arrow damage sources, excludes
unlit arrows even when their shooter holds a Fire Aspect weapon, and verifies
the single redirect against the installed 1.2.3 JAR and reobfuscated release.
Game-world combat has not been launched by the agent.
