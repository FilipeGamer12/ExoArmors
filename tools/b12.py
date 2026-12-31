"""Receitas alternativas na bancada e a janela de pesquisa que cresce."""
import b3
PT = '- Se um item tem mais de uma receita, um botão sobre a prévia deixa escolher qual usar. A escolha também vale quando ele é peça de outra montagem.\n- Na Pesquisa, a roda do mouse aproxima e afasta, e arrastar move a árvore.\n'
EN = '- If an item has more than one recipe, a button over the preview lets you pick which to use. The choice also applies when it is a part of another build.\n- In Research, the mouse wheel zooms and dragging moves the tree.\n'
def load(g): b3.edit('bench', ('As peças prontas ficam em Estoque.', PT+'As peças prontas ficam em Estoque.'), ('Finished pieces wait in Storage.', EN+'Finished pieces wait in Storage.'))
def lang(t):
    p = 'screen.exoarmors.'
    t(p+'suits', 'Armaduras nas docas', 'Suits in docks'); t(p+'suits.bay', '%s, vaga %s', '%s, bay %s'); t(p+'suits.of', '%s de %s', '%s of %s'); t(p+'suits.none', 'Nenhuma armadura guardada nas docas ligadas', 'No suits stored in the linked docks'); t(p+'suits.nodock', 'Nenhuma doca ligada. Encoste uma na bancada ou ligue por Cabo Exo', 'No dock linked. Place one next to the bench or link it with Exo Cable')
    t(p+'variant', 'Receita %s/%s', 'Recipe %s/%s'); t(p+'variant.title', 'Escolha a receita', 'Pick a recipe'); t(p+'variant.tip', 'Receita em uso: %s', 'Recipe in use: %s'); t(p+'variant.tip2', 'Vale também quando este item é peça de outra montagem', 'Also applies when this item is a part of another build')
