# ExoArmors

Mod de armaduras motorizadas para **Minecraft 1.21.1 (NeoForge)**: quatro trajes com modelo 3D próprio, pesquisa progressiva, docas que vestem você e integração com mods técnicos.

*Powered armor mod for Minecraft 1.21.1 (NeoForge). Fully translated to English in game.*

![MK2 Ranger e MK3 Enxame](docs/ranger-enxame.jpg)

## Armaduras

| | Estilo | Destaques |
|---|---|---|
| **MK1 Ferrolho** | latão e vapor | jato de vapor, martelo-pistão, salto a vapor |
| **MK2 Ranger** | traje de piloto | voo, disparos de íons, feixe carregado, scanner |
| **MK3 Enxame** | grafite e neon | seis zangões que caçam sozinhos ou atacam quem você apontar, plasma teleguiado, feixe, escudo; vem voando quando você chama |
| **MK4 Ultimate** | nanotecnologia | cabe num item da mochila ou do Curios; a mão vira ferramenta, reatores próprios, camuflagem, resgate automático e forma editável |

Tudo começa na **Bancada Exo**, que ocupa 2 blocos: junte dados, pesquise e monte as peças. Cada aba tem busca. O botão **?** da bancada abre o guia completo dentro do jogo.

![Bancada Exo](docs/bancada.jpg)

![HUD da MK3](docs/hud-mk3.jpg)

## Recursos

- Docas que vestem, guardam, recarregam e pintam as armaduras
- 27 módulos instaláveis, como bateria, ímã, suporte de vida, reatores e salto espacial
- Jervis, assistente a partir da MK3: rastreia minérios e encantamentos, guia ou voa até um lugar, vigia, guarda seus itens, avisa dos perigos e chama a armadura quando você precisa
- Visão térmica a partir da MK3 (na MK2, por módulo) e Carregador sem Fio para itens e blocos em volta
- Cabo Exo de 100 kFE/t, configurável lado a lado com a Chave Exo
- Docas com nome e armadura favorita; uma tecla própria para cada habilidade
- Comunicador: o Jervis sem armadura, na cabeça ou no Curios
- Reator da MK4 com grade própria: a posição das varetas e do resfriamento conta
- Cúpula: o escudo que protege também quem está perto
- Pontos marcados com nome, ícone e cor, compartilhados com JourneyMap e Xaero's Minimap (opcional)
- Doca MK3 com editor de nanotecnologia: formas prontas ou bloco a bloco, com projetos salvos e código para compartilhar
- HUD com estilo próprio em cada armadura, editável na tela
- Quase tudo ajustável na configuração

![Doca MK2 pintando uma armadura](docs/doca.jpg)

## Compatibilidade

Todos opcionais: Create, Mekanism, Applied Energistics 2, Refined Storage, Ender IO, XNet, Timeless and Classics Zero, Immersive Engineering, Ad Astra, JEI, Ponder, FTB Teams, Jade, The One Probe, Curios e Avaritia (Re:Avaritia e AvaritiaNeo).

- As receitas usam peças dos mods instalados, como placas de latão do Create na MK1.
- O auto craft do AE2 e do Refined Storage usa a Bancada Exo, e ela encomenda à rede o que faltar.
- As armaduras são à prova das balas do TaCZ conforme o calibre: MK1 até .45 ACP, MK2 até 5,56, MK3 até .45-70, e na MK4 só foguetes e .50 BMG perfurante ferem.
- Exoconduto no Ender IO, e Acoplador de Rede em cabos do AE2, do Refined Storage e do XNet.
- Com um terminal sem fio na mochila, o Jervis guarda os itens direto na rede.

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
