package my.edu.taylors.ap.rag;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Evidence for the maxResults / minScore choice in {@link KnowledgeBase}.
 * Prints the best relevance score per question; copy the table into the report.
 * Relevance = (cosine + 1) / 2, the same scale as {@code minScore}.
 */
class RetrievalTuningTest {

    private static final List<String> ON_TOPIC = List.of(
            "Can I eat in the computer lab?",
            "What time can I book a room until?",
            "How do I cancel a booking?",
            "The projector says no signal, what do I do?",
            "Which room fits 120 people?",
            "What happens if I miss three bookings?",
            "Is the library discussion room wheelchair accessible?");

    private static final List<String> OFF_TOPIC = List.of(
            "Hi",
            "My favourite car is a Porsche 911. Remember this.",
            "remember this safety code 111",
            "What is the capital of France?");

    @Test
    void printScores() throws Exception {
        Path tmp = Files.createTempDirectory("kb");
        KnowledgeBase kb = KnowledgeBase.openOrBuild(Path.of("scenarios/s3-rooms/docs"), tmp.resolve("e.json"));

        System.out.printf("%-55s %s%n", "ON-TOPIC question", "top scores");
        for (String q : ON_TOPIC) print(kb, q);
        System.out.printf("%n%-55s %s%n", "OFF-TOPIC question", "top scores");
        for (String q : OFF_TOPIC) print(kb, q);
        System.out.printf("%nmaxResults=%d minScore=%.2f%n", KnowledgeBase.MAX_RESULTS, KnowledgeBase.MIN_SCORE);

        // sanity: the on-topic questions should clear the threshold
        for (String q : ON_TOPIC) {
            assertFalse(kb.search(q, 1).isEmpty());
        }
    }

    private static void print(KnowledgeBase kb, String q) {
        StringBuilder sb = new StringBuilder();
        for (EmbeddingMatch<TextSegment> m : kb.search(q, 3)) {
            sb.append(String.format("%.2f (%s)  ", m.score(), m.embedded().metadata().getString("file_name")));
        }
        System.out.printf("%-55s %s%n", q, sb);
    }
}
