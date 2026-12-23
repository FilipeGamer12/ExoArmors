# ExoArmors

Mod de armaduras motorizadas para **Minecraft 1.21.1 (NeoForge)**: três trajes com modelo 3D próprio, pesquisa progressiva, docas que vestem você e integração com mods técnicos.

*Powered armor mod for Minecraft 1.21.1 (NeoForge). Fully translated to English in game.*

![MK2 Ranger e MK3 Enxame](docs/ranger-enxame.jpg)

## Armaduras

| | Estilo | Destaques |
|---|---|---|
| **MK1 Ferrolho** | latão e vapor | jato de vapor, martelo-pistão, salto a vapor |
| **MK2 Ranger** | traje de piloto | voo, disparos de íons, feixe carregado, scanner |
| **MK3 Enxame** | grafite e neon | seis zangões, plasma teleguiado, feixe, escudo; vem voando quando você chama |

Tudo começa na **Bancada Exo**, que ocupa 2 blocos: junte dados, pesquise e monte as peças. O botão **?** da bancada abre o guia completo dentro do jogo.

![Bancada Exo](docs/bancada.jpg)

![HUD da MK3](docs/hud-mk3.jpg)

## Recursos

- Docas que vestem, guardam, recarregam e pintam as armaduras
- 16 módulos instaláveis, como bateria, ímã, autorregeneração e suporte de vida
- HUD com estilo próprio em cada armadura, editável na tela
- Quase tudo ajustável na configuração

![Doca MK2 pintando uma armadura](docs/doca.jpg)

## Compatibilidade

Todos opcionais: Create, Mekanism, Applied Energistics 2, Refined Storage, Immersive Engineering, Ad Astra, JEI, Ponder, FTB Teams, Jade e The One Probe.

- As receitas usam peças dos mods instalados, como placas de latão do Create na MK1.
- O auto craft do AE2 e do Refined Storage usa a Bancada Exo, e ela encomenda à rede o que faltar.

## Addons

Outros mods podem criar armaduras, upgrades e itens. Veja [ADDONS.md](ADDONS.md) e o projeto pronto em [addon-exemplo](addon-exemplo/).

## Compilar

Precisa do Java 21.

```
gradlew build      compila (saída em ~/.gradle/exoarmors-build/libs)
gradlew deliver    compila e copia o jar para dist/
gradlew runClient  abre o jogo com o mod
```

Para compilar o addon de exemplo, rode `gradlew deliver` aqui e depois `gradlew build` dentro de `addon-exemplo`.

Modelos, texturas, sons, textos e receitas são gerados pelos scripts em `tools/` (Python com numpy e Pillow). Os arquivos prontos já estão no repositório.

## Vindo do ExoForge

Até a 0.6.0 o mod se chamava ExoForge. Apague o jar antigo antes de instalar; mundos da 0.6.0 continuam funcionando. Faça uma cópia do mundo antes.
