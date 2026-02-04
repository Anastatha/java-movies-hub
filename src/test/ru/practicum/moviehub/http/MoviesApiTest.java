package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.*;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ru.practicum.moviehub.http.HttpConstants.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MoviesApiTest {
    private static final String BASE_URL = "http://localhost:8080";

    private MoviesServer server;
    private MoviesStore store;
    private HttpClient client;
    private Gson gson;

    @BeforeAll
    void beforeAll() {
        store = new MoviesStore();
        server = new MoviesServer(store, 8080);
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        gson = new Gson();
    }

    @AfterAll
    void afterAll() {
        server.stop();
    }

    @BeforeEach
    void beforeEach() {
        store.clear();
    }

    private void assertJsonContentType(HttpResponse<?> response) {
        assertEquals(
                "application/json; charset=UTF-8",
                response.headers().firstValue("Content-Type").orElse("")
        );
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(OK, response.statusCode());
        assertJsonContentType(response);

        List<Movie> movies =
                gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());

        assertTrue(movies.isEmpty());
    }

    @Test
    void getMovies_whenNotEmpty_returnsMovies() throws Exception {
        store.add("Matrix", 1999);
        store.add("Inception", 2010);

        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(OK, response.statusCode());
        assertJsonContentType(response);

        List<Movie> movies =
                gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());

        assertEquals(2, movies.size());
    }

    @Test
    void getMoviesByYear_whenExists_returnsFilteredList() throws Exception {
        store.add("Movie1", 2020);
        store.add("Movie2", 2021);
        store.add("Movie3", 2020);

        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH + "?year=2020"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(OK, response.statusCode());
        assertJsonContentType(response);

        List<Movie> movies =
                gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());

        assertEquals(2, movies.size());
    }

    @Test
    void getMoviesByYear_whenNoMatches_returnsEmpty() throws Exception {
        store.add("Movie", 2022);

        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH + "?year=1990"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(200, response.statusCode());

        List<Movie> movies =
                gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());

        assertTrue(movies.isEmpty());
    }

    @Test
    void postMovie_whenValid_returnsMovie() throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("title", "Avatar");
        json.addProperty("year", 2009);

        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(OK, response.statusCode());
        assertJsonContentType(response);

        Movie movie = gson.fromJson(response.body(), Movie.class);
        assertEquals("Avatar", movie.title());
        assertEquals(2009, movie.year());
        assertTrue(movie.id() > 0);
    }

    @Test
    void postMovie_whenEmptyTitle_returns422() throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("title", "");
        json.addProperty("year", 2020);

        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(422, response.statusCode());
        assertTrue(response.body().contains("title"));
    }

    @Test
    void getMovieById_whenExists_returnsMovie() throws Exception {
        Movie movie = store.add("Interstellar", 2014);

        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH + "/" + movie.id()))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(200, response.statusCode());

        Movie result = gson.fromJson(response.body(), Movie.class);
        assertEquals("Interstellar", result.title());
        assertEquals(2014, result.year());
    }

    @Test
    void getMovieById_whenNotExists_returns404() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH + "/999"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(404, response.statusCode());
    }

    @Test
    void deleteMovie_whenExists_returns204() throws Exception {
        Movie movie = store.add("Titanic", 1997);

        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH + "/" + movie.id()))
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(204, response.statusCode());
        assertTrue(store.getAll().isEmpty());
    }

    @Test
    void deleteMovie_whenNotExists_returns404() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH + "/123"))
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(NOT_FOUND, response.statusCode());
        assertJsonContentType(response);
    }

    @Test
    void deleteMovies_withoutId_returns405() throws Exception {
        HttpResponse<String> response = client.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(BASE_URL + MOVIES_PATH))
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        assertEquals(METHOD_NOT_ALLOWED, response.statusCode());
    }
}
