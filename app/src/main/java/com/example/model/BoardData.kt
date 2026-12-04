package com.example.model

import androidx.compose.ui.graphics.Color

object BoardData {
    const val INITIAL_BANK_PIOUX = 100_000_000L
    const val PRISON_TILE_INDEX = 14 // Case 15 : Prison d'Astrub
    const val PRISON_BAIL = 150_000L

    private val IncarnamColor = Color(0xFF66BB6A)
    private val AstrubColor = Color(0xFF29B6F6)
    private val AmaknaColor = Color(0xFF8D6E63)
    private val BontaColor = Color(0xFF00ACC1)
    private val BrakmarColor = Color(0xFFD32F2F)
    private val SufokiaColor = Color(0xFF26A69A)
    private val PandalaColor = Color(0xFFFB8C00)
    private val FrigostColor = Color(0xFF3F51B5)
    private val OtomaiColor = Color(0xFFEC407A)
    private val DimensionColor = Color(0xFF7B1FA2)
    private val DonjonColor = Color(0xFF37474F)
    private val ZaapColor = Color(0xFF00897B)

    private fun prop(
        id: Int,
        name: String,
        short: String,
        color: Color,
        group: String,
        price: Long,
        shape: TileShape = TileShape.SQUARE
    ): PropertyTile {
        val baseRent = (price * 0.14).toLong().coerceAtLeast(15_000L)
        return PropertyTile(
            id = id,
            name = name,
            shortName = short,
            type = TileType.PROPERTY,
            shape = shape,
            groupColor = color,
            groupName = group,
            price = price,
            rentBase = baseRent,
            rent1House = baseRent * 3,
            rent2House = baseRent * 6,
            rent3House = baseRent * 10,
            rentHotel = baseRent * 16,
            houseCost = (price * 0.55).toLong(),
            mortgageValue = price / 2
        )
    }

    private fun donjon(id: Int, name: String, short: String, price: Long = 280_000L) = PropertyTile(
        id = id,
        name = name,
        shortName = short,
        type = TileType.DONJON,
        shape = TileShape.PENTAGON,
        groupColor = DonjonColor,
        groupName = "Donjon",
        price = price,
        rentBase = 55_000L,
        mortgageValue = price / 2
    )

    private fun zaap(id: Int, name: String, short: String, price: Long = 220_000L) = PropertyTile(
        id = id,
        name = name,
        shortName = short,
        type = TileType.ZAAP,
        shape = TileShape.HEXAGON,
        groupColor = ZaapColor,
        groupName = "Zaap",
        price = price,
        rentBase = 40_000L,
        mortgageValue = price / 2
    )

    // Exact 101 cases (id = 0..100 -> Case 1..101)
    // Shapes: SQUARE (très courant), TRIANGLE (courant), CIRCLE (moins courant),
    // DIAMOND (losange), EXPLOSION (piques pièges), HEXAGON, PENTAGON, OCTAGON, SHIELD, STAR (très rare)
    val tiles: List<PropertyTile> = listOf(
        // 1..10
        PropertyTile(0, "Porte d'Incarnam (DÉPART)", "DÉPART", TileType.GO, TileShape.OCTAGON, groupColor = Color(0xFF0E5A36)),
        prop(1, "Pâturages d'Incarnam", "Pâturages", IncarnamColor, "Incarnam", 80_000L, TileShape.SQUARE),
        PropertyTile(2, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        prop(3, "Lac d'Incarnam", "Lac Cél.", IncarnamColor, "Incarnam", 90_000L, TileShape.TRIANGLE),
        PropertyTile(4, "Case Gage de Piou", "Gage !", TileType.GAGE_TILE, TileShape.SHIELD, groupColor = Color(0xFF8E24AA)),
        prop(5, "Forêt d'Incarnam", "Forêt", IncarnamColor, "Incarnam", 100_000L, TileShape.SQUARE),
        donjon(6, "Donjon d'Incarnam", "Dj Incar.", 220_000L),
        PropertyTile(7, "Embûche des Tofus", "Piège !", TileType.TRAP_ZONE, TileShape.EXPLOSION, groupColor = Color(0xFFD32F2F)),
        prop(8, "Cimetière d'Incarnam", "Cimet.", IncarnamColor, "Incarnam", 110_000L, TileShape.TRIANGLE),
        PropertyTile(9, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),

        // 11..20
        prop(10, "Place d'Astrub", "Pl. Astrub", AstrubColor, "Astrub", 130_000L, TileShape.SQUARE),
        prop(11, "Forêt d'Astrub", "F. Astrub", AstrubColor, "Astrub", 140_000L, TileShape.SQUARE),
        zaap(12, "Zaap d'Astrub", "Zaap Ast."),
        prop(13, "Mines d'Astrub", "Mines", AstrubColor, "Astrub", 150_000L, TileShape.TRIANGLE),
        PropertyTile(14, "Prison d'Astrub", "PRISON", TileType.PRISON, TileShape.OCTAGON, groupColor = Color(0xFFE65100)),
        prop(15, "Champs d'Astrub", "Champs", AstrubColor, "Astrub", 160_000L, TileShape.SQUARE),
        PropertyTile(16, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        prop(17, "Calanques d'Astrub", "Calanq.", AstrubColor, "Astrub", 170_000L, TileShape.DIAMOND),
        PropertyTile(18, "Case Gage du Bouftou", "Gage !", TileType.GAGE_TILE, TileShape.TRIANGLE, groupColor = Color(0xFF8E24AA)),
        donjon(19, "Donjon des Bouftous", "Dj Bouf.", 260_000L),

        // 21..30
        prop(20, "Village d'Amakna", "Amakna", AmaknaColor, "Amakna", 190_000L, TileShape.SQUARE),
        PropertyTile(21, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        prop(22, "Château d'Amakna", "Château", AmaknaColor, "Amakna", 210_000L, TileShape.SQUARE),
        PropertyTile(23, "Dîme du Roi Allister", "Taxe", TileType.TAX, TileShape.DIAMOND, groupColor = Color(0xFF5D4037), price = 140_000L),
        prop(24, "Coin des Bouftous", "Bouftous", AmaknaColor, "Amakna", 220_000L, TileShape.TRIANGLE),
        prop(25, "Forêt d'Amakna", "F. Amakna", AmaknaColor, "Amakna", 230_000L, TileShape.SQUARE),
        PropertyTile(26, "Piège des Roublards", "Piège !", TileType.TRAP_ZONE, TileShape.EXPLOSION, groupColor = Color(0xFFD32F2F)),
        prop(27, "Territoire des Porcos", "Porcos", AmaknaColor, "Amakna", 240_000L, TileShape.SQUARE),
        zaap(28, "Zaap du Château", "Zaap Chât."),
        PropertyTile(29, "Patrouille de Milice", "PRISON !", TileType.GO_TO_PRISON, TileShape.EXPLOSION, groupColor = Color(0xFFB71C1C)),

        // 31..40
        prop(30, "Porte de Bonta", "Bonta", BontaColor, "Bonta", 260_000L, TileShape.SQUARE),
        PropertyTile(31, "Case Gage de Bonta", "Gage !", TileType.GAGE_TILE, TileShape.TRIANGLE, groupColor = Color(0xFF8E24AA)),
        prop(32, "Quartier des Forgerons", "Forger.", BontaColor, "Bonta", 270_000L, TileShape.SQUARE),
        PropertyTile(33, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        prop(34, "Arène de Bonta", "Arène B.", BontaColor, "Bonta", 290_000L, TileShape.DIAMOND),
        donjon(35, "Donjon des Craqueleurs", "Dj Craq.", 300_000L),
        prop(36, "Palais de Bonta", "Palais B.", BontaColor, "Bonta", 310_000L, TileShape.SQUARE),
        PropertyTile(37, "Case Étoile d'Ecaflip", "ÉTOILE", TileType.STAR_BONUS, TileShape.STAR, groupColor = Color(0xFFD4A017)),
        prop(38, "Tour des Ordres", "Tour B.", BontaColor, "Bonta", 320_000L, TileShape.TRIANGLE),
        PropertyTile(39, "Taxe des Ailes", "Taxe", TileType.TAX, TileShape.DIAMOND, groupColor = Color(0xFF5D4037), price = 180_000L),

        // 41..50
        prop(40, "Porte de Brâkmar", "Brâkmar", BrakmarColor, "Brâkmar", 340_000L, TileShape.SQUARE),
        prop(41, "Quartier des Bûcherons", "Bûcher.", BrakmarColor, "Brâkmar", 350_000L, TileShape.SQUARE),
        PropertyTile(42, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        prop(43, "Arène de Brâkmar", "Arène Br.", BrakmarColor, "Brâkmar", 360_000L, TileShape.TRIANGLE),
        PropertyTile(44, "Bombe de Brâkmar", "Piège !", TileType.TRAP_ZONE, TileShape.EXPLOSION, groupColor = Color(0xFFD32F2F)),
        zaap(45, "Zaap de Brâkmar", "Zaap Brâk."),
        prop(46, "Landes de Sidimote", "Sidimote", BrakmarColor, "Brâkmar", 380_000L, TileShape.SQUARE),
        PropertyTile(47, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        prop(48, "Tour de Brâkmar", "Tour Br.", BrakmarColor, "Brâkmar", 400_000L, TileShape.DIAMOND),
        donjon(49, "Donjon du Bworker", "Dj Bwork.", 340_000L),

        // 51..60
        prop(50, "Port de Sufokia", "Sufokia", SufokiaColor, "Sufokia", 420_000L, TileShape.SQUARE),
        PropertyTile(51, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.TRIANGLE, groupColor = Color(0xFF1565C0)),
        prop(52, "Récifs de Sufokia", "Récifs", SufokiaColor, "Sufokia", 430_000L, TileShape.SQUARE),
        PropertyTile(53, "Taxe Maritime", "Taxe", TileType.TAX, TileShape.DIAMOND, groupColor = Color(0xFF5D4037), price = 220_000L),
        prop(54, "Temple d'Oktapodas", "Oktapod.", SufokiaColor, "Sufokia", 450_000L, TileShape.SQUARE),
        PropertyTile(55, "Embuscade de Milice", "PRISON !", TileType.GO_TO_PRISON, TileShape.EXPLOSION, groupColor = Color(0xFFB71C1C)),
        prop(56, "Abysses de Sufokia", "Abysses", SufokiaColor, "Sufokia", 470_000L, TileShape.TRIANGLE),
        PropertyTile(57, "Case Gage des Mers", "Gage !", TileType.GAGE_TILE, TileShape.SHIELD, groupColor = Color(0xFF8E24AA)),
        zaap(58, "Zaap de Sufokia", "Zaap Suf."),
        PropertyTile(59, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),

        // 61..70
        prop(60, "Pont de Pandala", "Pandala", PandalaColor, "Pandala", 490_000L, TileShape.SQUARE),
        prop(61, "Pandala Eau (Akwadala)", "Akwadala", PandalaColor, "Pandala", 510_000L, TileShape.TRIANGLE),
        PropertyTile(62, "Mine de Bambou", "Piège !", TileType.TRAP_ZONE, TileShape.EXPLOSION, groupColor = Color(0xFFD32F2F)),
        prop(63, "Pandala Feu (Feudala)", "Feudala", PandalaColor, "Pandala", 530_000L, TileShape.SQUARE),
        donjon(64, "Donjon des Kitsounes", "Dj Kit.", 380_000L),
        prop(65, "Pandala Terre (Terrdala)", "Terrdala", PandalaColor, "Pandala", 550_000L, TileShape.SQUARE),
        PropertyTile(66, "Case Gage Pandawa", "Gage !", TileType.GAGE_TILE, TileShape.TRIANGLE, groupColor = Color(0xFF8E24AA)),
        prop(67, "Pandala Air (Aerdala)", "Aerdala", PandalaColor, "Pandala", 570_000L, TileShape.SQUARE),
        PropertyTile(68, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        PropertyTile(69, "Taxe du Bambou", "Taxe", TileType.TAX, TileShape.DIAMOND, groupColor = Color(0xFF5D4037), price = 260_000L),

        // 71..80
        prop(70, "Bourgade de Frigost", "Frigost", FrigostColor, "Frigost", 600_000L, TileShape.SQUARE),
        PropertyTile(71, "Étoile Boréale (Frigost)", "ÉTOILE", TileType.STAR_BONUS, TileShape.STAR, groupColor = Color(0xFFD4A017)),
        prop(72, "Forêt des Pins Perdus", "Pins Per.", FrigostColor, "Frigost", 620_000L, TileShape.SQUARE),
        zaap(73, "Zaap de Frigost", "Zaap Frig."),
        prop(74, "Berceau d'Alma", "Alma", FrigostColor, "Frigost", 650_000L, TileShape.TRIANGLE),
        PropertyTile(75, "Case Gage Glacé", "Gage !", TileType.GAGE_TILE, TileShape.TRIANGLE, groupColor = Color(0xFF8E24AA)),
        prop(76, "Tannerie Écarlate", "Tannerie", FrigostColor, "Frigost", 680_000L, TileShape.SQUARE),
        PropertyTile(77, "Piège de Givrefoux", "Piège !", TileType.TRAP_ZONE, TileShape.EXPLOSION, groupColor = Color(0xFFD32F2F)),
        donjon(78, "Château du Comte Harebourg", "Dj Comte", 450_000L),
        prop(79, "Mont Torrideau", "Torrideau", FrigostColor, "Frigost", 710_000L, TileShape.SQUARE),

        // 81..90
        prop(80, "Plage de Corail (Otomaï)", "Otomaï", OtomaiColor, "Otomaï", 740_000L, TileShape.SQUARE),
        PropertyTile(81, "Garde d'Otomaï", "PRISON !", TileType.GO_TO_PRISON, TileShape.EXPLOSION, groupColor = Color(0xFFB71C1C)),
        prop(82, "Jungle Obscure", "Jungle", OtomaiColor, "Otomaï", 760_000L, TileShape.TRIANGLE),
        PropertyTile(83, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),
        prop(84, "Arbre Hakam", "Hakam", OtomaiColor, "Otomaï", 790_000L, TileShape.SQUARE),
        PropertyTile(85, "Taxe d'Alchimie", "Taxe", TileType.TAX, TileShape.DIAMOND, groupColor = Color(0xFF5D4037), price = 320_000L),
        prop(86, "Canopée d'Otomaï", "Canopée", OtomaiColor, "Otomaï", 820_000L, TileShape.SQUARE),
        PropertyTile(87, "Case Gage Chimique", "Gage !", TileType.GAGE_TILE, TileShape.TRIANGLE, groupColor = Color(0xFF8E24AA)),
        PropertyTile(88, "Piège Toxique", "Piège !", TileType.TRAP_ZONE, TileShape.EXPLOSION, groupColor = Color(0xFFD32F2F)),
        PropertyTile(89, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.CIRCLE, groupColor = Color(0xFF1565C0)),

        // 91..100
        prop(90, "Dimension Enutrosor", "Enutrosor", DimensionColor, "Dimensions", 880_000L, TileShape.SQUARE),
        PropertyTile(91, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.TRIANGLE, groupColor = Color(0xFF1565C0)),
        prop(92, "Dimension Srambad", "Srambad", DimensionColor, "Dimensions", 920_000L, TileShape.SQUARE),
        zaap(93, "Zaap Dimensionnel", "Zaap Dim."),
        prop(94, "Dimension Xélorium", "Xélorium", DimensionColor, "Dimensions", 960_000L, TileShape.TRIANGLE),
        PropertyTile(95, "Case Gage Temporel", "Gage !", TileType.GAGE_TILE, TileShape.TRIANGLE, groupColor = Color(0xFF8E24AA)),
        prop(96, "Dimension Ecaflipus", "Ecaflipus", DimensionColor, "Dimensions", 1_050_000L, TileShape.SQUARE),
        PropertyTile(97, "Carte Destin (150)", "Carte", TileType.CARD_EVENT, TileShape.DIAMOND, groupColor = Color(0xFF1565C0)),
        PropertyTile(98, "Taxe Divine", "Taxe", TileType.TAX, TileShape.OCTAGON, groupColor = Color(0xFF5D4037), price = 400_000L),
        prop(99, "Autel du Dofus Ébène", "D. Ébène", DimensionColor, "Dimensions", 1_200_000L, TileShape.SQUARE),

        // 101 (id = 100) — Rare Star Sanctuary!
        PropertyTile(
            id = 100,
            name = "Étoile des 6 Dofus (Case 101)",
            shortName = "6 DOFUS",
            type = TileType.DOFUS_SANCTUARY,
            shape = TileShape.STAR,
            groupColor = Color(0xFFD4A017)
        )
    )

    // Exact 150 Cartes de Jeu (50 Gages, 50 Pièges, 50 Trésors/Dofus)
    val all150Cards: List<GameCard> = buildList {
        val gagePrompts = listOf(
            "Crie « POUR LA GLOIRE DES DOUZE ! » comme un vrai Iop !" to 120_000L,
            "Parle avec la voix d'un vieil Enutrof avare jusqu'à ton prochain tour !" to 140_000L,
            "Mime un Bouftou qui charge pendant 8 secondes !" to 110_000L,
            "Fais un compliment épique à ton adversaire le plus riche !" to 100_000L,
            "Mime un Crâ qui bande son arc et tire une flèche invisible !" to 105_000L,
            "Tiens en équilibre sur un pied comme un Pandawa pendant 10 secondes !" to 130_000L,
            "Chante 5 secondes de ta chanson préférée façon barde d'Amakna !" to 150_000L,
            "Fais 5 pompes ou 8 squats d'entraînement de Sacrieur !" to 180_000L,
            "Imite le rire diabolique d'un Sram qui pose un piège !" to 115_000L,
            "Donne un surnom héroïque à chaque joueur autour de toi !" to 125_000L,
            "Parle en rimes sur ton prochain tour comme un Sadida poète !" to 145_000L,
            "Reste figé comme un bouclier de Féca pendant 12 secondes !" to 120_000L,
            "Explique pourquoi les Pioux dorés sont meilleurs que les Kamas en 10s !" to 135_000L,
            "Fais le bruit d'un Zaap qui se téléporte « BZZZ-VROUM ! »" to 95_000L,
            "Tape dans la main de ton voisin en disant « Vive l'Alliance ! »" to 100_000L,
            "Fais une grimace de Gobelin affamé devant tout le monde !" to 110_000L,
            "Épelle le mot « E-N-U-T-R-O-S-O-R » à l'envers (ou tente-le) !" to 160_000L,
            "Compte de 10 à 0 façon compte à rebours de bombe Roublard !" to 105_000L,
            "Fais le cri d'un Tofu pris dans une toile d'Arakne !" to 110_000L,
            "Déclare solennellement : « Je suis le futur maître des 101 cases ! »" to 100_000L,
            "Fais tourner un doigt en l'air comme l'horloge d'un Xélor pendant 10s !" to 115_000L,
            "Mime que tu couves un œuf de Dofus précieux !" to 125_000L,
            "Invente un cri de guerre original pour ton personnage !" to 130_000L,
            "Imite un Dragon Osamodas qui crache du feu (sans te brûler) !" to 120_000L,
            "Donne une tape amicale dans le dos du joueur qui a le moins de Pioux !" to 110_000L
        )
        // 50 Gages (1..50)
        for (i in 0 until 50) {
            val (desc, reward) = gagePrompts[i % gagePrompts.size]
            val bonusScale = reward + ((i / gagePrompts.size) * 40_000L)
            add(
                GameCard(
                    id = i + 1,
                    category = CardCategory.GAGE,
                    title = "Gage #${i + 1} des Douze",
                    description = "$desc\nRéussite : +${formatExactPioux(bonusScale)} de la Banque !\nRefus : -${formatExactPioux(bonusScale / 2)}.",
                    actionType = CardActionType.GAGE_CHALLENGE,
                    value = bonusScale,
                    secondaryValue = bonusScale / 2
                )
            )
        }

        // 50 Pièges & Coups Bas (51..100)
        val trapTemplates = listOf(
            Triple("Embuscade de Sram", "Vous recevez un Piège gratuit à poser sur le plateau !", CardActionType.GRANT_FREE_TRAP),
            Triple("Larcin d'Ecaflip", "Vous volez 180 000 Pioux au joueur le plus riche (hors alliés) !", CardActionType.STEAL_RICHEST),
            Triple("Taxe Pirate des Zoths", "Chaque joueur non-allié vous verse 60 000 Pioux !", CardActionType.STEAL_ALL),
            Triple("Dénonciation à la Milice", "Envoyez immédiatement votre plus riche rival non-allié en Prison !", CardActionType.SEND_RIVAL_TO_PRISON),
            Triple("Piège à Ressort", "Reculez de 4 cases sur le plateau !", CardActionType.MOVE_STEPS),
            Triple("Racket de Brâkmar", "Vous payez 120 000 Pioux à la Banque.", CardActionType.PAY_BANK),
            Triple("Arsenal de Roublard", "Recevez 2 Pièges gratuits pour piéger les autres joueurs !", CardActionType.GRANT_FREE_TRAP),
            Triple("Contrôle de Douane", "Direction la Prison d'Astrub sans passer par la case Départ !", CardActionType.GO_TO_PRISON),
            Triple("Bouclier Anti-Piège", "Une aura de Féca vous protège des pièges pendant 3 tours !", CardActionType.GRANT_SHIELD),
            Triple("Pickpocket d'Astrub", "Volez 250 000 Pioux au joueur le plus fortuné !", CardActionType.STEAL_RICHEST)
        )
        for (i in 0 until 50) {
            val (title, desc, action) = trapTemplates[i % trapTemplates.size]
            val value = when (action) {
                CardActionType.GRANT_FREE_TRAP -> if (i % 7 == 6) 2L else 1L
                CardActionType.STEAL_RICHEST -> if (i % 2 == 0) 180_000L else 250_000L
                CardActionType.STEAL_ALL -> 60_000L + (i % 3) * 20_000L
                CardActionType.PAY_BANK -> 120_000L + (i % 4) * 30_000L
                CardActionType.MOVE_STEPS -> -4L
                CardActionType.GRANT_SHIELD -> 3L
                else -> 0L
            }
            add(
                GameCard(
                    id = 51 + i,
                    category = CardCategory.PIEGE,
                    title = "$title #${i + 1}",
                    description = desc,
                    actionType = action,
                    value = value
                )
            )
        }

        // 50 Trésors & Dofus (101..150)
        val treasureTemplates = listOf(
            Triple("Coffre d'Enutrof", "La Banque vous verse 350 000 Pioux !", CardActionType.COLLECT_BANK),
            Triple("Éclat de Dofus Émeraude", "La Banque vous offre 500 000 Pioux !", CardActionType.COLLECT_BANK),
            Triple("Portail Zaap Rapide", "Avancez de 7 cases vers l'avant !", CardActionType.MOVE_STEPS),
            Triple("Clé du Donjon & Prison", "Gardez cette Clé pour sortir gratuitement de Prison !", CardActionType.GRANT_PRISON_KEY),
            Triple("Défi du Coffre-Fort", "Mini-Jeu spécial : tentez de rafler jusqu'à 500 000 Pioux de la Banque !", CardActionType.TRIGGER_MINIGAME),
            Triple("Duel de Dés Dofus", "Affrontez le petit Piou doré aux dés pour gagner 400 000 Pioux !", CardActionType.TRIGGER_MINIGAME),
            Triple("Bénédiction du Dofus Turquoise", "La Banque vous octroie 750 000 Pioux !", CardActionType.COLLECT_BANK),
            Triple("Téléportation au Départ", "Retournez à la Porte d'Incarnam et touchez +300 000 Pioux !", CardActionType.MOVE_TO),
            Triple("Jackpot du Sanctuaire", "Téléportez-vous directement à la Case 101 (Sanctuaire des 6 Dofus) !", CardActionType.MOVE_TO),
            Triple("Trésor Oublié d'Amakna", "La Banque vous remet 250 000 Pioux !", CardActionType.COLLECT_BANK)
        )
        for (i in 0 until 50) {
            val (title, desc, action) = treasureTemplates[i % treasureTemplates.size]
            val value = when (action) {
                CardActionType.COLLECT_BANK -> when {
                    title.contains("Turquoise") -> 750_000L
                    title.contains("Émeraude") -> 500_000L
                    title.contains("Coffre") -> 350_000L
                    else -> 250_000L + (i % 3) * 50_000L
                }
                CardActionType.MOVE_STEPS -> 7L
                CardActionType.MOVE_TO -> if (title.contains("Sanctuaire")) 100L else 0L
                CardActionType.TRIGGER_MINIGAME -> if (i % 2 == 0) 0L else 1L
                else -> 0L
            }
            add(
                GameCard(
                    id = 101 + i,
                    category = CardCategory.TRESOR,
                    title = "$title #${i + 1}",
                    description = desc,
                    actionType = action,
                    value = value
                )
            )
        }
    }
}
