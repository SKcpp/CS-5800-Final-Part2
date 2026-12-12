import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

/** The Adapter turns TVmaze's JSON into our records (via a local HTTP stub with real TVmaze-shaped JSON). */
class TvMazeAdapterTest {

    @Test
    void adaptsShowsEpisodesAndMissingShows() throws Exception
    {
        String show = """
                {"id":44933,"name":"Severance","genres":["Drama","Science-Fiction"],"status":"Running",
                 "premiered":"2022-02-18","network":null,"webChannel":{"id":310,"name":"Apple TV"},
                 "summary":"<p><b>Severance</b> is about work.</p>","image":{"medium":"http://img/1.jpg"},
                 "rating":{"average":8.4},"_links":{}}""";
        String episodes = """
                [{"id":1,"season":1,"number":1,"name":"Pilot","airdate":"2022-02-18",
                  "airstamp":"2022-02-18T12:00:00+00:00","runtime":57},
                 {"id":2,"season":1,"number":null,"name":"Special","airdate":"","airstamp":null}]""";
        try (StubServer stub = new StubServer()
                .on("/shows/44933", show)
                .on("/shows/44933/episodes", episodes)
                .on("/search/shows", "[{\"score\":1.0,\"show\":" + show + "}]")) 
        {
            TvMazeShowProvider adapter = new TvMazeShowProvider(stub.url());

            ShowInfo s = adapter.show(44933).orElseThrow();
            assertEquals("Apple TV", s.network(), "falls back to webChannel when network is null");
            assertEquals("Severance is about work.", s.summary(), "HTML removed");
            assertEquals(List.of("Drama", "Science-Fiction"), s.genres());
            assertEquals("http://img/1.jpg", s.imageUrl());

            assertEquals("Severance", adapter.search("sev").get(0).name());

            List<EpisodeInfo> eps = adapter.episodes(44933).orElseThrow();
            assertEquals("2022-02-18T12:00:00Z", eps.get(0).airstamp(), "offset normalised to UTC");
            assertTrue(eps.get(0).hasAiredBy(Instant.parse("2023-01-01T00:00:00Z")));
            assertNull(eps.get(1).airstamp());
            assertFalse(eps.get(1).hasAiredBy(Instant.parse("2030-01-01T00:00:00Z")), "unknown air time never counts");

            assertEquals(Optional.empty(), adapter.show(1), "404 becomes empty");
        }
    }
}
