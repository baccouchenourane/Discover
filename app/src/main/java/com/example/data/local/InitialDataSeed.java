package com.example.data.local;

import androidx.annotation.NonNull;
import com.example.data.model.Episode;
import com.example.data.model.VisualResource;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Jeu de données initial (catalogue de 6 épisodes et 34 visuels synchronisés,
 * incluant les épisodes et visuels documentés NASA).
 */
public final class InitialDataSeed {

    private InitialDataSeed() {
        // Classe utilitaire non instanciable
    }

    private static final List<Episode> EPISODES = Collections.unmodifiableList(Arrays.asList(
            new Episode(
                    1L,
                    "Pourquoi notre cerveau nous joue des tours ?",
                    "De l'effet McGurk aux biais de confirmation, plongez dans les mécanismes fascinants par lesquels notre système cognitif interprète, filtre et parfois déforme la réalité.",
                    "Psychologie",
                    180,
                    "audio_psychology",
                    "cover_psychology",
                    "Découverte",
                    3,
                    "Psychologie, Biais cognitifs, Neurosciences, Perception"
            ),
            new Episode(
                    2L,
                    "Comment l'Univers a-t-il commencé ?",
                    "Du mystère de la singularité primordiale à l'inflation cosmique : retracez les premières fractions de seconde de l'Univers et la découverte du rayonnement fossile.",
                    "Sciences",
                    210,
                    "audio_science",
                    "cover_science",
                    "Intermédiaire",
                    4,
                    "Cosmologie, Astrophysique, Big Bang, Planck"
            ),
            new Episode(
                    3L,
                    "Qu'est-ce qui rend une vie heureuse ?",
                    "D'Aristote aux penseurs stoïciens, une exploration intemporelle de l'art de vivre, de l'eudaimonia et de la recherche d'une paix intérieure durable.",
                    "Philosophie",
                    195,
                    "audio_philosophy",
                    "cover_philosophy",
                    "Découverte",
                    3,
                    "Philosophie antique, Bonheur, Stoïcisme, Aristote"
            ),
            new Episode(
                    4L,
                    "Les Mystères de la Bibliothèque d'Alexandrie",
                    "Centre névralgique de la pensée antique fondé par les Ptolémées : ses 500 000 rouleaux de papyrus, ses génies résidents et son héritage sauvé des flammes.",
                    "Culture générale",
                    190,
                    "audio_history",
                    "cover_history",
                    "DISCOVER Originals",
                    "Avancé",
                    3,
                    "Histoire antique, Bibliothèque d'Alexandrie, Savoir, Égypte"
            ),
            new Episode(
                    5L,
                    "What Voyager Teaches Us From One Light-Day Away",
                    "Près de 50 ans après son lancement, la sonde Voyager 1 atteint un jalon historique : un jour-lumière de la Terre. Avec la chercheuse Jamie Rankin (NASA), explorez l'espace interstellaire au-delà de la bulle solaire.",
                    "NASA",
                    2039,
                    "audio_voyager",
                    "cover_nasa_voyager",
                    "NASA's Curious Universe — Saison 14, Épisode 2",
                    "Intermédiaire",
                    34,
                    "NASA, Voyager, Espace interstellaire, Héliosphère, Planètes"
            ),
            new Episode(
                    6L,
                    "Welcome to the Dark Side",
                    "Explorez le côté sombre du cosmos avec les télescopes Euclid et Nancy Grace Roman : matière noire, toile cosmique, énergie noire, lentilles gravitationnelles et supernovas pour comprendre l'expansion de l'univers.",
                    "NASA",
                    1525,
                    "audio_dark_side",
                    "cover_nasa_dark_side",
                    "NASA's Curious Universe — Édition Encore (Euclid & Roman)",
                    "Avancé",
                    25,
                    "NASA, Euclid, Matière noire, Énergie noire, Télescope Roman"
            )
    ));

    private static final List<VisualResource> VISUAL_RESOURCES = Collections.unmodifiableList(Arrays.asList(
            // --- Épisode 1 : Psychologie ---
            new VisualResource(
                    101L,
                    1L,
                    "Le Biais de Confirmation",
                    "Le filtre cognitif qui sélectionne et retient uniquement les données qui renforcent nos opinions antérieures tout en ignorant les faits contradictoires.",
                    "illustration",
                    "vis_confirmation_bias",
                    "Wason (1960) & Nickerson (1998) - Review of General Psychology",
                    15,
                    "Image provisoire",
                    "N/A",
                    "https://doi.org/10.1037/1089-2680.2.2.175"
            ),
            new VisualResource(
                    102L,
                    1L,
                    "L'Effet McGurk : Illusion Multisensorielle",
                    "Démonstration expérimentale où la vision modifie l'audition. Le mouvement des lèvres 'ga' synchronisé avec l'audio 'ba' produit l'illusion d'entendre 'da'.",
                    "document",
                    "vis_kahneman_systems",
                    "McGurk & MacDonald (1976) - Nature 264, 746-748",
                    48,
                    "Image provisoire",
                    "N/A",
                    "https://doi.org/10.1038/264746a0"
            ),
            new VisualResource(
                    103L,
                    1L,
                    "Système 1 et Système 2 (Kahneman)",
                    "Architecture de la pensée : le Système 1, intuitif et automatique, versus le Système 2, réflexif, analytique et coûteux en énergie mentale.",
                    "illustration",
                    "vis_kahneman_systems",
                    "Daniel Kahneman (2011) - Système 1 / Système 2 : Les deux vitesses de la pensée",
                    90,
                    "Image provisoire",
                    "N/A",
                    "https://fsgbooks.com/thinkingfastandslow"
            ),
            new VisualResource(
                    104L,
                    1L,
                    "Synapses et Plasticité Neuronale",
                    "Visualisation des interconnexions dendritiques s'adaptant continuellement face à l'apprentissage et à la remise en question des schémas mentaux.",
                    "image",
                    "vis_confirmation_bias",
                    "Nature Neuroscience Review - Synaptic Plasticity & Cognitive Adaptation",
                    140,
                    "Image provisoire",
                    "N/A",
                    "https://nature.com/articles/nrn.2022"
            ),

            // --- Épisode 2 : Sciences ---
            new VisualResource(
                    201L,
                    2L,
                    "La Singularité et l'Inflation Cosmique",
                    "À 10⁻³² seconde après l'origine, l'espace-temps subit une expansion vertigineuse, étirant les fluctuations quantiques primitives à l'échelle cosmique.",
                    "illustration",
                    "cover_science",
                    "Alan Guth (1981) - Inflationary universe: A possible solution to horizon problems",
                    20,
                    "Image provisoire",
                    "N/A",
                    "https://doi.org/10.1103/PhysRevD.23.347"
            ),
            new VisualResource(
                    202L,
                    2L,
                    "Le Fond Diffus Cosmologique (CMB)",
                    "Cartographie thermique de l'Univers à 380 000 ans, captée par l'observatoire spatial Planck. Les minuscules variations de température sont les germes des galaxies actuelles.",
                    "document",
                    "vis_cosmic_microwave",
                    "ESA / Mission Spatiale Planck (Data Release 2018)",
                    60,
                    "Image provisoire",
                    "N/A",
                    "https://sci.esa.int/web/planck"
            ),
            new VisualResource(
                    203L,
                    2L,
                    "La Loi de Hubble-Lemaître & Décalage vers le Rouge",
                    "L'analyse spectroscopique montre que les galaxies lointaines s'éloignent à des vitesses proportionnelles à leur distance, confirmant l'expansion de l'univers.",
                    "illustration",
                    "cover_science",
                    "Georges Lemaître (1927) & Edwin Hubble (1929)",
                    115,
                    "Image provisoire",
                    "N/A",
                    "https://pnas.org/doi/10.1073/pnas.15.3.168"
            ),
            new VisualResource(
                    204L,
                    2L,
                    "L'Aube Cosmique et James Webb (JWST)",
                    "Images en champ ultra-profond révélant les toutes premières protogalaxies apparues seulement 300 millions d'années après le Big Bang.",
                    "image",
                    "cover_science",
                    "NASA / ESA / CSA - James Webb Space Telescope Early Universe Survey",
                    165,
                    "Image provisoire",
                    "N/A",
                    "https://webbtelescope.org"
            ),

            // --- Épisode 3 : Philosophie ---
            new VisualResource(
                    301L,
                    3L,
                    "L'Eudaimonia selon Aristote",
                    "Pour Aristote, le bonheur n'est ni la fortune ni le simple plaisir sensible, mais l'épanouissement actif du potentiel humain guidé par la sagesse pratique (phronesis).",
                    "illustration",
                    "cover_philosophy",
                    "Aristote - Éthique à Nicomaque, Livres I et X",
                    22,
                    "Image provisoire",
                    "N/A",
                    "https://remacle.org/bloodwolf/philosophes/Aristote/table.htm"
            ),
            new VisualResource(
                    302L,
                    3L,
                    "Le Jardin d'Épicure et la Modération",
                    "La philosophie épicurienne classe les désirs : naturels et nécessaires (amitié, philosophie, pain), face aux désirs artificiels sources d'anxiété permanente.",
                    "image",
                    "cover_philosophy",
                    "Épicure - Lettre à Ménécée & Maximes Capitales",
                    68,
                    "Image provisoire",
                    "N/A",
                    "https://remacle.org/bloodwolf/philosophes/epicure/menecee.htm"
            ),
            new VisualResource(
                    303L,
                    3L,
                    "La Citadelle Intérieure de Marc Aurèle",
                    "Dichotomie stoïcienne du contrôle (Hêgemonikon) : préserver sa souveraineté intérieure en distinguant ce qui dépend de notre volonté de ce qui échappe à notre emprise.",
                    "document",
                    "vis_stoic_citadel",
                    "Marc Aurèle - Pensées pour moi-même (Traduction Hadot)",
                    120,
                    "Image provisoire",
                    "N/A",
                    "https://remacle.org/bloodwolf/philosophes/aurele/table.htm"
            ),
            new VisualResource(
                    304L,
                    3L,
                    "Le Paradoxe Hédoniste & Sens de la Vie",
                    "La quête directe et obsessionnelle du plaisir produit la lassitude et l'insatisfaction. Le bonheur survient comme une conséquence d'un engagement signifiant envers autrui.",
                    "illustration",
                    "vis_stoic_citadel",
                    "Viktor Frankl - Découvrir un sens à sa vie avec la logothérapie",
                    160,
                    "Image provisoire",
                    "N/A",
                    "https://editions-jclattes.fr/livre/decouvrir-un-sens-a-sa-vie"
            ),

            // --- Épisode 4 : Culture générale ---
            new VisualResource(
                    401L,
                    4L,
                    "Le Mouseîon et le Phare d'Alexandrie",
                    "Fondée au IIIe siècle avant notre ère par Ptolémée Ier Sôter, l'institution alexandrine associait sanctuaire des muses, observatoire céleste et jardin botanique.",
                    "image",
                    "cover_history",
                    "Reconstitution du Centre d'Études Alexandrines (CEAlex)",
                    20,
                    "Image provisoire",
                    "N/A",
                    "https://cealex.org"
            ),
            new VisualResource(
                    402L,
                    4L,
                    "Les Papyrus et les Pinakes de Callimaque",
                    "Le grand bibliothécaire Callimaque créa le tout premier catalogue raisonné de la littérature antique, précurseur de la bibliothéconomie moderne.",
                    "document",
                    "vis_alexandria_scroll",
                    "Bibliothèque Nationale de France & Manuscrits d'Oxyrhynque",
                    65,
                    "Image provisoire",
                    "N/A",
                    "https://gallica.bnf.fr"
            ),
            new VisualResource(
                    403L,
                    4L,
                    "Ératosthène et la Circonférence Terrestre",
                    "Par la trigonométrie et la mesure des ombres solaires le jour du solstice entre Alexandrie et Syène (Assouan), Ératosthène détermina la taille de la Terre.",
                    "illustration",
                    "vis_eratosthenes_earth",
                    "Cléomède - De motu circulari corporum caelestium",
                    115,
                    "Image provisoire",
                    "N/A",
                    "https://remacle.org/bloodwolf/erudits/cleomede/theorie.htm"
            ),
            new VisualResource(
                    404L,
                    4L,
                    "Hypatie et la Transmission du Savoir Antique",
                    "Dernière grande mathématicienne et philosophe de l'Antiquité tardive, commentatrice de Ptolémée et Diophante, symbole de la liberté de penser.",
                    "image",
                    "vis_alexandria_scroll",
                    "Synésios de Cyrène - Correspondance & Écrits philosophiques",
                    155,
                    "Image provisoire",
                    "N/A",
                    "https://remacle.org/bloodwolf/philosophes/synesius/lettres.htm"
            ),

            // --- Épisode 5 : NASA - What Voyager Teaches Us From One Light-Day Away ---
            new VisualResource(
                    501L,
                    5L,
                    "Voyager en simulateur spatial au JPL (1977)",
                    "Des techniciens entourent l'une des sondes Voyager dans la chambre de simulation spatiale de 25 pieds du Jet Propulsion Laboratory de la NASA, le 27 avril 1977.",
                    "image",
                    "vis_nasa_voyager_sim_1977",
                    "NASA / Jet Propulsion Laboratory (JPL) — 27 avril 1977",
                    55,
                    "NASA / JPL",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/"
            ),
            new VisualResource(
                    502L,
                    5L,
                    "Lancement de Voyager 2 (20 août 1977)",
                    "Décollage de Voyager 2 le 20 août 1977, deux semaines avant Voyager 1, pour profiter d'un alignement exceptionnel des planètes géantes qui n'a lieu qu'une fois tous les 176 ans.",
                    "image",
                    "vis_nasa_voyager_launch",
                    "NASA — Kennedy Space Center (1977)",
                    195,
                    "NASA",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/"
            ),
            new VisualResource(
                    503L,
                    5L,
                    "Jupiter et ses lunes Io et Europe (Voyager 1)",
                    "Photographie prise par Voyager 1 le 13 février 1979 montrant Io au-dessus de la Grande Tache Rouge et Europe au-dessus des nuages joviens, révélant volcans et océan sous la glace.",
                    "image",
                    "vis_nasa_jupiter_moons",
                    "NASA / Voyager 1 (13 février 1979)",
                    270,
                    "NASA / JPL",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/jupiter/"
            ),
            new VisualResource(
                    504L,
                    5L,
                    "Les anneaux C et B de Saturne (Voyager 2)",
                    "Vue composite prise à travers des filtres ultraviolet, clair et vert par Voyager 2 à 2,7 millions de kilomètres de Saturne, révélant la structure fine de ses anneaux.",
                    "image",
                    "vis_nasa_saturn_rings",
                    "NASA / Voyager 2 — Rencontre avec Saturne (1981)",
                    345,
                    "NASA / JPL",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/saturn/"
            ),
            new VisualResource(
                    505L,
                    5L,
                    "Uranus observée par Voyager 2 (1986)",
                    "Premier survol historique d'Uranus en 1986 : sous son apparence bleu pâle uniforme, l'analyse révèle des nuages profonds et une dynamique atmosphérique singulière.",
                    "image",
                    "vis_nasa_uranus",
                    "NASA / Voyager 2 (1986)",
                    405,
                    "NASA / JPL",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/uranus/"
            ),
            new VisualResource(
                    506L,
                    5L,
                    "Neptune et la Grande Tache Sombre",
                    "Image reconstruite à partir de deux clichés de Voyager 2 (1989) montrant la Grande Tache Sombre et des nuages blancs rapides sur la planète la plus venteuse du système solaire.",
                    "image",
                    "vis_nasa_neptune",
                    "NASA / Voyager 2 (1989)",
                    455,
                    "NASA / JPL",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/neptune/"
            ),
            new VisualResource(
                    507L,
                    5L,
                    "Un point bleu pâle (Pale Blue Dot)",
                    "Version retraitée pour le 30e anniversaire (2020) du célèbre portrait pris à plus de 6 milliards de km : la Terre apparaît comme un minuscule grain bleu dans un rayon de lumière.",
                    "document",
                    "vis_nasa_pale_blue_dot",
                    "NASA / JPL-Caltech — Carl Sagan & Ed Stone (1990 / 2020)",
                    510,
                    "NASA / JPL-Caltech",
                    "Domaine public NASA",
                    "https://science.nasa.gov/resource/voyager-1s-pale-blue-dot/"
            ),
            new VisualResource(
                    508L,
                    5L,
                    "L'Héliosphère et l'Héliopause",
                    "Schéma de la bulle magnétique protectrice du Soleil : Voyager 1 a franchi l'héliopause vers l'espace interstellaire en 2012, suivi par Voyager 2 en 2018.",
                    "illustration",
                    "vis_nasa_heliosphere",
                    "NASA Goddard / Voyager Interstellar Mission",
                    660,
                    "NASA",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/interstellar-mission/"
            ),
            new VisualResource(
                    509L,
                    5L,
                    "Ed Stone, scientifique du projet Voyager (1972–2022)",
                    "Ed Stone lors d'une conférence de presse en 2013 après l'annonce historique de l'entrée de Voyager 1 dans le milieu interstellaire. Il a guidé la science de Voyager pendant 50 ans.",
                    "image",
                    "vis_nasa_ed_stone",
                    "NASA — Conférence de presse 2013",
                    1065,
                    "NASA / Carla Cioffi",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/"
            ),
            new VisualResource(
                    510L,
                    5L,
                    "Premier croissant Terre-Lune depuis l'espace",
                    "Le 18 septembre 1977, Voyager 1 capture pour la première fois la Terre et la Lune réunies en croissant sur une seule image, à 11,66 millions de kilomètres.",
                    "document",
                    "vis_nasa_earth_moon",
                    "NASA / Voyager 1 (18 septembre 1977)",
                    1860,
                    "NASA / JPL",
                    "Domaine public NASA",
                    "https://science.nasa.gov/mission/voyager/"
            ),

            // --- Épisode 6 : NASA - Welcome to the Dark Side ---
            new VisualResource(
                    601L,
                    6L,
                    "01. Lancement du télescope spatial Euclid",
                    "Décollage de la fusée Falcon 9 emportant le télescope spatial Euclid en juillet 2023 pour cartographier un tiers du ciel et sonder matière noire et énergie noire.",
                    "image",
                    "vis_nasa_euclid_launch",
                    "European Space Agency – Euclid lift-off / Penn Today",
                    30,
                    "ESA / SpaceX — Euclid lift-off",
                    "ESA / NASA",
                    "https://penntoday.upenn.edu"
            ),
            new VisualResource(
                    602L,
                    6L,
                    "02. Matière noire — Amas de galaxies",
                    "Visualisation d'un amas de galaxies : le halo bleu représente la distribution de matière noire invisible estimée grâce aux effets de lentille gravitationnelle.",
                    "illustration",
                    "vis_nasa_dark_matter",
                    "NASA Astrophysics — CMB Science Analysis Group",
                    120,
                    "NASA Astrophysics",
                    "Domaine public NASA",
                    "https://science.nasa.gov"
            ),
            new VisualResource(
                    603L,
                    6L,
                    "03. Cosmic Web — La toile cosmique",
                    "Simulation de la structure à grande échelle de l'univers : les galaxies se regroupent le long d'immenses filaments de matière noire séparés par de vastes vides cosmiques.",
                    "illustration",
                    "vis_nasa_cosmic_web",
                    "Simulation cosmologique de la toile cosmique",
                    210,
                    "Astrophysics Simulation / Business Insider Japan",
                    "Illustration scientifique",
                    "https://www.businessinsider.jp"
            ),
            new VisualResource(
                    604L,
                    6L,
                    "04. Énergie noire — Expansion accélérée de l'univers",
                    "Chronologie cosmique de 13,7 milliards d'années montrant l'inflation initiale, la formation des galaxies puis l'accélération récente de l'expansion due à l'énergie noire.",
                    "document",
                    "vis_nasa_dark_energy",
                    "NASA / WMAP — Roman Space Telescope / eoPortal",
                    300,
                    "NASA / WMAP",
                    "Domaine public NASA",
                    "https://www.eoportal.org"
            ),
            new VisualResource(
                    605L,
                    6L,
                    "05. Lentille gravitationnelle",
                    "La masse colossale d'un amas de galaxies et de sa matière noire courbe l'espace-temps et déforme la lumière des galaxies situées en arrière-plan.",
                    "illustration",
                    "vis_nasa_gravitational_lensing",
                    "NASA Astrophysics — CMB Science Analysis Group",
                    480,
                    "NASA Astrophysics",
                    "Domaine public NASA",
                    "https://science.nasa.gov"
            ),
            new VisualResource(
                    606L,
                    6L,
                    "06. Supernova SN 1987A (Télescope James Webb)",
                    "Observation infrarouge de SN 1987A par le télescope James Webb : les supernovas de type Ia servent de balises lumineuses pour mesurer l'expansion de l'univers.",
                    "image",
                    "vis_nasa_supernova_1987a",
                    "NASA – Webb Reveals New Structures Within Iconic Supernova",
                    660,
                    "NASA / ESA / CSA — JWST",
                    "Domaine public NASA",
                    "https://science.nasa.gov"
            ),
            new VisualResource(
                    607L,
                    6L,
                    "07. Nancy Grace Roman Space Telescope",
                    "Illustration du futur télescope spatial Roman de la NASA, doté d'un champ de vision cent fois plus large que Hubble pour cartographier l'univers sombre à grande échelle.",
                    "illustration",
                    "vis_nasa_roman_telescope",
                    "NASA / WIRED — Nancy Grace Roman Space Telescope",
                    840,
                    "NASA Goddard",
                    "Domaine public NASA",
                    "https://es.wired.com"
            ),
            new VisualResource(
                    608L,
                    6L,
                    "08. Galaxie d'Andromède (NASA / Hubble)",
                    "La galaxie spirale d'Andromède vue par Hubble : le télescope Roman pourra observer des étendues entières de galaxies similaires en un seul cliché panoramique.",
                    "image",
                    "vis_nasa_andromeda",
                    "NASA, Hubble Space Telescope — Andromeda Galaxy",
                    960,
                    "NASA / Hubble Telescope",
                    "Domaine public NASA",
                    "https://medium.com"
            )
    ));

    @NonNull
    public static List<Episode> getEpisodes() {
        return EPISODES;
    }

    @NonNull
    public static List<VisualResource> getVisualResources() {
        return VISUAL_RESOURCES;
    }
}
