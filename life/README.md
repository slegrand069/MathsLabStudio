# Jeu de la vie

Ce module contient le moteur, le contrôleur, la caméra et les outils d’édition du Jeu de la vie de Conway. L’écran et les favoris locaux sont gérés par `:composeApp`.

## Composer une grille

1. En pause, ouvrez le panneau d’édition et sélectionnez un outil pour modifier la grille à n’importe quel niveau de zoom. Chaque point touché correspond à la cellule qui le contient, même sous un pixel par cellule.
2. Pour déplacer la grille, désélectionnez l’outil actif ou utilisez deux doigts. Le pincement conserve sa fonction de zoom.
3. Dans **Favoris**, utilisez **Insérer** pour ajouter un motif au centre de la grille visible en conservant le cadrage. Le centre de la boîte englobante est aligné au plus près du centre de la vue, à une demi-cellule près sur chaque axe.
4. Répétez les insertions, en déplaçant la grille pour placer plusieurs exemplaires du même motif. Les cellules vivantes se cumulent. Une insertion qui ajoute des cellules peut être annulée avec **Annuler la dernière intervention**.
5. Utilisez **Lecture** pour lancer la simulation une fois la composition terminée.
