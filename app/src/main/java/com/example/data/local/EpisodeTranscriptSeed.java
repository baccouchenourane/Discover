package com.example.data.local;

import androidx.annotation.NonNull;
import com.example.data.model.TranscriptSegment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Transcriptions horodatées pour le karaoké synchronisé et l'ancrage contextuel de l'assistant IA.
 */
public final class EpisodeTranscriptSeed {

    private EpisodeTranscriptSeed() {
        // Classe utilitaire non instanciable
    }

    private static final List<TranscriptSegment> SEGMENTS = Collections.unmodifiableList(Arrays.asList(
            // --- Épisode 1 : Pourquoi notre cerveau nous joue des tours ? (0..180s) ---
            new TranscriptSegment(1L, 0, 15,
                    "Bienvenue dans DISCOVER. Chaque seconde, votre cerveau reçoit des millions d'informations sensorielles et doit reconstruire votre réalité."),
            new TranscriptSegment(1L, 15, 32,
                    "Prenons d'abord le biais de confirmation : notre esprit filtre inconsciemment les preuves pour ne retenir que ce qui valide nos croyances."),
            new TranscriptSegment(1L, 32, 48,
                    "Comme l'ont montré Wason et Nickerson, nous cherchons moins la vérité objective que la cohérence rassurante de nos opinions."),
            new TranscriptSegment(1L, 48, 68,
                    "Plus étonnant encore : l'effet McGurk. Lorsque vos yeux voient des lèvres prononcer « ga » pendant que vos oreilles entendent « ba », votre cerveau fusionne les deux signaux."),
            new TranscriptSegment(1L, 68, 90,
                    "Résultat : vous avez la certitude absolue d'entendre « da ». La vision réécrit littéralement votre perception auditive en temps réel."),
            new TranscriptSegment(1L, 90, 115,
                    "Daniel Kahneman explique ces raccourcis par deux systèmes : le Système 1, rapide, intuitif et automatique, qui gère l'urgence sans effort."),
            new TranscriptSegment(1L, 115, 140,
                    "Face à lui, le Système 2 est lent, analytique et exigeant en énergie. Pour économiser nos ressources, le cerveau laisse souvent le Système 1 décider."),
            new TranscriptSegment(1L, 140, 162,
                    "Heureusement, nos réseaux synaptiques restent plastiques toute la vie. Chaque prise de conscience recâble progressivement ces circuits."),
            new TranscriptSegment(1L, 162, 180,
                    "Connaître nos illusions cognitives, c'est déjà reprendre la main sur notre attention et notre esprit critique."),

            // --- Épisode 2 : Comment l'Univers a-t-il commencé ? (0..210s) ---
            new TranscriptSegment(2L, 0, 20,
                    "Remontons quatorze milliards d'années en arrière, à l'instant où le temps, l'espace et la matière n'existaient pas encore sous leur forme actuelle."),
            new TranscriptSegment(2L, 20, 40,
                    "À dix puissance moins trente-deux seconde après l'origine, l'inflation cosmique propulse l'espace dans une expansion vertigineuse."),
            new TranscriptSegment(2L, 40, 60,
                    "Selon la théorie d'Alan Guth, d'infimes fluctuations quantiques sont étirées à des échelles astronomiques, préparant la future trame des galaxies."),
            new TranscriptSegment(2L, 60, 88,
                    "Trois cent quatre-vingt mille ans plus tard, la lumière s'échappe enfin : c'est le Fond Diffus Cosmologique, véritable photo de bébé de l'Univers."),
            new TranscriptSegment(2L, 88, 115,
                    "Cartographié avec une précision inouïe par le satellite Planck, ce rayonnement fossile révèle des écarts thermiques d'un cent-millième de degré."),
            new TranscriptSegment(2L, 115, 140,
                    "Dans les années 1920, Georges Lemaître et Edwin Hubble montrent que les galaxies s'éloignent : leur lumière rougit par décalage spectral."),
            new TranscriptSegment(2L, 140, 165,
                    "Plus une galaxie est lointaine, plus elle fuit vite, preuve irréfutable que le tissu même de l'espace-temps continue de s'étirer."),
            new TranscriptSegment(2L, 165, 190,
                    "Aujourd'hui, le télescope spatial James Webb sonde l'aube cosmique et observe les toutes premières protogalaxies nées peu après le Big Bang."),
            new TranscriptSegment(2L, 190, 210,
                    "Chaque photon capté dans le noir du ciel est une lettre venue des origines mêmes de notre cosmos."),

            // --- Épisode 3 : Qu'est-ce qui rend une vie heureuse ? (0..195s) ---
            new TranscriptSegment(3L, 0, 22,
                    "Depuis l'Antiquité, une même question traverse les siècles : le bonheur est-il une chance extérieure ou une discipline intérieure ?"),
            new TranscriptSegment(3L, 22, 45,
                    "Pour Aristote, la réponse tient en un mot : l'Eudaimonia. Il ne s'agit pas d'un simple plaisir fugace, mais d'un accomplissement durable."),
            new TranscriptSegment(3L, 45, 68,
                    "Vivre une vie bonne, c'est exercer ses vertus avec discernement et sagesse pratique tout au long de son existence."),
            new TranscriptSegment(3L, 68, 95,
                    "Dans son jardin d'Athènes, Épicure propose une autre voie : trier nos désirs entre ceux qui sont naturels et nécessaires, et les désirs vains."),
            new TranscriptSegment(3L, 95, 120,
                    "L'amitié fidèle, la simplicité et le dialogue philosophique suffisent alors à apaiser les tourments de l'âme."),
            new TranscriptSegment(3L, 120, 142,
                    "Plus tard, l'empereur Marc Aurèle bâtit sa citadelle intérieure : distinguer ce qui dépend de nous de ce qui échappe à notre contrôle."),
            new TranscriptSegment(3L, 142, 160,
                    "En acceptant les événements extérieurs tout en cultivant nos jugements, nous préservons une liberté intérieure inaltérable."),
            new TranscriptSegment(3L, 160, 195,
                    "Enfin, le paradoxe hédoniste de Viktor Frankl nous rappelle que le bonheur ne se poursuit pas directement : il naît du sens que nous donnons à nos actes."),

            // --- Épisode 4 : Les Mystères de la Bibliothèque d'Alexandrie (0..190s) ---
            new TranscriptSegment(4L, 0, 20,
                    "Imaginez une cité côtière où les navires du monde entier débarquent non seulement des épices, mais des manuscrits venus de chaque civilisation."),
            new TranscriptSegment(4L, 20, 42,
                    "Au troisième siècle avant notre ère, le Mouseîon d'Alexandrie réunit sous un même toit un temple des muses, un observatoire et des salles d'étude."),
            new TranscriptSegment(4L, 42, 65,
                    "Face au phare monumental éclairant la Méditerranée, les Ptolémées rêvent de rassembler la totalité du savoir écrit de l'humanité."),
            new TranscriptSegment(4L, 65, 90,
                    "Pour ordonner des centaines de milliers de rouleaux de papyrus, le poète Callimaque invente les Pinakes, premier grand catalogue thématique."),
            new TranscriptSegment(4L, 90, 115,
                    "Grâce à cette classification pionnière, savants et voyageurs pouvaient retrouver instantanément un traité d'astronomie ou une tragédie grecque."),
            new TranscriptSegment(4L, 115, 138,
                    "C'est ici qu'Ératosthène compare l'ombre portée d'un obélisque à Alexandrie et d'un puits à Syène le jour du solstice d'été."),
            new TranscriptSegment(4L, 138, 155,
                    "Avec un simple bâton et de la géométrie, il calcule la circonférence de la Terre avec une précision stupéfiante."),
            new TranscriptSegment(4L, 155, 190,
                    "Des siècles plus tard, la philosophe et mathématicienne Hypatie incarnera jusqu'au bout l'esprit critique d'Alexandrie, transmis bien au-delà des flammes."),

            // --- Épisode 5 : NASA - What Voyager Teaches Us From One Light-Day Away (0..2039s) ---
            new TranscriptSegment(5L, 0, 55,
                    "Jacob Pinter introduces NASA's Curious Universe: only two human-made spacecraft, Voyager 1 and Voyager 2, have ever left the Sun's protective bubble."),
            new TranscriptSegment(5L, 55, 195,
                    "On November 18, 2026, Voyager 1 reaches one light-day from Earth—over 16 billion miles away, where a radio round trip takes 48 hours. Jamie Rankin reflects on this multi-generational milestone."),
            new TranscriptSegment(5L, 195, 270,
                    "Launched in August and September 1977, Voyager 2 and Voyager 1 embarked on a Grand Tour taking advantage of a rare once-in-176-years alignment of the outer planets."),
            new TranscriptSegment(5L, 270, 345,
                    "In 1979, the Voyagers reached Jupiter, spotting lightning on another planet for the first time, intense volcanoes on Io, and clues of a hidden liquid ocean under Europa's ice."),
            new TranscriptSegment(5L, 345, 405,
                    "In 1980 and 1981, the twin probes swept past Saturn and its intricate rings before splitting paths: Voyager 1 headed upward above the planetary plane while Voyager 2 flew onward."),
            new TranscriptSegment(5L, 405, 455,
                    "Voyager 2 visited Uranus in 1986—an icy blue world whose subtle atmospheric clouds still revealed dynamic clues about giant planet weather."),
            new TranscriptSegment(5L, 455, 510,
                    "Three and a half years later in 1989, Voyager 2 reached Neptune, revealing the Great Dark Spot and the fastest winds ever measured in the solar system."),
            new TranscriptSegment(5L, 510, 660,
                    "Before powering down their cameras, Voyager looked back to capture the Family Portrait and the Pale Blue Dot—Carl Sagan and Ed Stone unveiling Earth as less than a pixel from 4 billion miles away."),
            new TranscriptSegment(5L, 660, 900,
                    "Carrying the Golden Record and its greetings in 55+ languages, the Voyagers entered their interstellar campaign, probing the heliosphere until Voyager 1 crossed the heliopause in 2012 and Voyager 2 in 2018."),
            new TranscriptSegment(5L, 900, 1065,
                    "Heliophysicist Jamie Rankin explains how Voyager directly touches interstellar plasma, protons, and ripples from coronal mass ejections even a light-day away from Earth."),
            new TranscriptSegment(5L, 1065, 1320,
                    "Jamie recalls arriving at Caltech six days after the heliopause crossing and being welcomed by Voyager Project Scientist Ed Stone, who led the team with patience and listening for 50 years."),
            new TranscriptSegment(5L, 1320, 1560,
                    "Voyager 1's plasma wave instrument let scientists hear rising interstellar tones, proving plasma density increases beyond the Sun's protective magnetic shield—a place full of surprises."),
            new TranscriptSegment(5L, 1560, 1860,
                    "Engineers carefully manage plutonium power margins and turn off heaters to buy extra science years, recovering from unexpected anomalies like a 48-hour communication blackout."),
            new TranscriptSegment(5L, 1860, 2039,
                    "Looking back at Voyager's legacy—from the 1977 Earth-Moon crescent to Voyager 2 reaching one light-day around 2035—Jamie hopes it inspires humanity on how far teamwork can take us."),

            // --- Épisode 6 : NASA - Welcome to the Dark Side (0..1525s) ---
            new TranscriptSegment(6L, 0, 30,
                    "Jacob Pinter opens this Curious Universe encore episode exploring the dark universe—the mysterious 95% of the cosmos made of dark matter and dark energy."),
            new TranscriptSegment(6L, 30, 120,
                    "Astrophysicist Jason Rhodes shares the thrilling moment Euclid launched aboard a Falcon 9 rocket in July 2023 to map a third of the sky and measure the dark universe."),
            new TranscriptSegment(6L, 120, 210,
                    "Before Euclid's launch, hosts Patty Boyd and astronomer Ami Choi explain that ordinary atoms are only 5% of the cosmos, while dark matter makes up about 25%—detected only through gravity."),
            new TranscriptSegment(6L, 210, 300,
                    "From Fritz Zwicky's galaxy clusters to Vera Rubin's flat galaxy rotation curves, astronomers saw invisible dark matter scaffolding pulling galaxies together along cosmic filaments."),
            new TranscriptSegment(6L, 300, 480,
                    "Even more mysterious is dark energy—roughly 70% of the universe—an unknown force driving cosmic expansion to accelerate faster and faster instead of slowing down under gravity."),
            new TranscriptSegment(6L, 480, 660,
                    "To weigh the dark side, Euclid uses gravitational lensing: just as ripples on a swimming pool distort a penny underneath, massive clusters bend light from distant background galaxies."),
            new TranscriptSegment(6L, 660, 840,
                    "Astronomers also measure cosmic expansion with Type Ia supernovas—standard-candle explosions acting like known-brightness flashlights across billions of light-years—and test candidates like MACHOs and WIMPs."),
            new TranscriptSegment(6L, 840, 960,
                    "Together, ESA's Euclid (with NASA's infrared detectors) and NASA's upcoming Nancy Grace Roman Space Telescope will survey hundreds of millions of galaxies over a hundred times Hubble's field of view."),
            new TranscriptSegment(6L, 960, 1250,
                    "Instead of needing hundreds of pointings to mosaic Andromeda, Roman can capture vast swaths of galaxies in one shot—while resolving deep cosmic mysteries about whether dark energy evolves over time."),
            new TranscriptSegment(6L, 1250, 1525,
                    "Now sending down stunning early galaxy images and preparing cosmological releases, Euclid and Roman stand at the threshold of potentially rewriting our fundamental physics of the cosmos.")
    ));

    /**
     * Retourne la liste triée des segments de transcription pour l'épisode demandé.
     */
    @NonNull
    public static List<TranscriptSegment> getForEpisode(long episodeId) {
        List<TranscriptSegment> filtered = new ArrayList<>();
        for (TranscriptSegment segment : SEGMENTS) {
            if (segment.episodeId == episodeId) {
                filtered.add(segment);
            }
        }
        Collections.sort(filtered, Comparator.comparingInt(s -> s.startSeconds));
        return filtered;
    }
}
