# OMZ — equipamentos (armadura e itens)

Este projeto é o mod **reconstruído como código-fonte** (o repositório só tinha o `.jar`) + o suporte
a equipar armaduras e itens nos 4 lutadores (OMZ, Christal, Roxy, Lily).

## Como usar no jogo
| Ação | Resultado |
|---|---|
| Clique direito com uma peça de armadura | Equipa no slot certo (capacete/peitoral/calça/bota) |
| Clique direito com qualquer outro item | Vai para a mão principal |
| Agachado + clique direito com item | Vai para a mão secundária (escudo vai para ela sozinho) |
| Agachado + clique direito de mão vazia | Devolve uma peça por clique (mão, mão 2, capacete, peitoral, calça, bota) |
| Já tinha algo no slot | A peça antiga volta para o seu inventário |

Também funciona por comando (`ArmorItems` = pé, calça, peito, cabeça):
```
/summon omz:omz ~ ~ ~ {ArmorItems:[{id:"minecraft:diamond_boots",Count:1b},{id:"minecraft:diamond_leggings",Count:1b},{id:"minecraft:diamond_chestplate",Count:1b},{id:"minecraft:diamond_helmet",Count:1b}],HandItems:[{id:"minecraft:diamond_sword",Count:1b},{id:"minecraft:shield",Count:1b}]}
/item replace entity @e[type=omz:lily,limit=1] armor.head with minecraft:golden_helmet
```
Quem recebe equipamento não some por despawn e dropa tudo ao morrer. Proteção da armadura e dano
da arma valem de verdade (os atributos do item são aplicados pelo próprio Minecraft).

## Ovos de invocação e boss bar
Cada lutador tem seu ovo (aba *Spawn Eggs* do criativo): `omz_spawn_egg`, `christal_spawn_egg`,
`roxy_spawn_egg`, `lily_spawn_egg`.

Só a entidade gerada **por ovo** (ou dispenser com ovo) ganha a boss bar, com o nome do lutador e a
vida em tempo real. Cores: Omz azul, Christal roxa, Roxy vermelha, Lily rosa. `/summon` não ganha barra.
* Entidades com barra não somem por despawn.
* A marca fica salva no NBT (`OmzBossBar`), então a barra volta ao recarregar o mundo.
* A barra aparece para os jogadores que estão vendo a entidade (alcance de rastreamento dela).
* Mudar a cor: `bossBarColor()` em cada `*Entity.java`.

## Como foi feito
* `OmzFighterEntity` — lógica de equipar/desequipar (os slots de equipamento já existem em `Monster`,
  e o Minecraft já salva no NBT e sincroniza com o cliente).
* `OmzRig` (novo) — na hora de carregar o modelo, mede a malha de cada personagem (vértices dominados
  por cada osso) e cria peças de armadura com os **mesmos UVs das texturas de armadura do vanilla**,
  no tamanho real do corpo: cabeça, tronco, braço/antebraço, coxa/canela/pé. Cada peça segue o osso
  animado (skin matrix), então acompanha Idle, Walking, Running e o soco.
* `OmzFighterRenderer` — desenha armadura (com brilho de encantamento, couro tingido e texturas de
  armadura de outros mods que usam o caminho padrão) e itens nas mãos (mesma transformação do vanilla).
* `OmzModel` — só ganhou 3 métodos de leitura (`bindPositions`, `dominantBones`, `findBone`).

## Morph (transformar jogador em lutador)
Comando (precisa de permissão 2 / op):
```
/omzmorph <omz|christal|roxy|lily>              transforma você
/omzmorph <omz|christal|roxy|lily> <jogadores>  transforma os jogadores (ex.: @a, @p, Nome)
/omzmorph clear [jogadores]                     volta ao normal
/omzmorph get [jogador]                         mostra o morph atual
```
O que acontece com quem está transformado:
* O corpo vira o modelo animado do lutador (Idle, Walking, Running; soco ao bater), com nome acima da cabeça,
  e a armadura/itens do jogador aparecem no modelo pelo mesmo rig dos lutadores.
* A hitbox vira a do lutador (0,9 x 2,55; agachado 2,1) e a altura dos olhos acompanha. Para desativar,
  `RESIZE_HITBOX = false` em `MorphManager.java`.
* O morph fica salvo no jogador (sobrevive a morte, logout e reinício) e é sincronizado para todos que o veem
  (pacote `MorphSyncPacket`, canal `omz:main`).
* Só visual: vida, dano e velocidade continuam os do jogador.

Arquivos: `morph/` (estado, rede, eventos, comando) e `client/MorphClient*.java` (animação e troca do render).
`OmzFighterRenderer` agora aceita qualquer `LivingEntity`, então o jogador usa o mesmo renderer dos lutadores.

## Compilar
Requer JDK 17.
```bash
# 1) copie modelos/texturas do jar original para os recursos
./setup-assets.sh ../omz-mod/mod/omz-1_0_0.jar
# 2) gere o wrapper do Gradle (ou copie gradlew/ gradle/ de um MDK Forge 1.20.1-47.x)
gradle wrapper --gradle-version 8.1.1
# 3) build
./gradlew build          # jar final em build/libs/omz-1.2.0.jar (já reobfuscado)
./gradlew runClient      # para testar direto
```
> O código usa os nomes oficiais (Mojang) — o ForgeGradle reobfusca no `build`. Se você compila de outro
> jeito (nomes SRG `m_xxxx_`), será preciso converter os nomes.

## Ajustes finos (tudo em `OmzRig.java`)
* `ITEM_SCALE` — tamanho dos itens na mão (padrão 0.625 = tamanho do vanilla).
* `PALM_FACTOR` / `GRIP_LIFT` — onde o cabo do item fica na palma.
* Altura do peitoral: `shoulderY + 0.03f` e `Hips - 0.03f` em `build()`.
* Se uma peça ficar larga/estreita demais: percentis 2%–98% em `Builder.make` (cabelo e franjas da malha
  podem inflar as medidas; aumente o corte, ex. 5%–95%).

## Limitações conhecidas
* Morph: poses de nadar, planar (elytra) e dormir não têm animação (o modelo fica em pé); a mão em primeira
  pessoa continua sendo a do jogador; em tetos baixos a hitbox maior pode sufocar o jogador.
* A malha original do personagem continua por baixo; armaduras são caixas rígidas por segmento, então
  no cotovelo/joelho muito dobrado pode aparecer uma pequena fresta.
* Armaduras de mods com modelo 3D próprio (GeckoLib etc.) só aparecem se usarem a textura padrão
  `models/armor/<material>_layer_N.png`. Trims de armadura não são desenhados.
* **Não consegui compilar nem rodar o jogo no meu ambiente** (sem o toolchain do Forge). Verifiquei a
  sintaxe e simulei a matemática de encaixe com as poses reais dos modelos, mas o primeiro `runClient`
  pode pedir ajuste de alguma constante acima.
