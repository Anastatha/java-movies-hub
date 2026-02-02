package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;
    private final Gson gson = new GsonBuilder()
            .disableHtmlEscaping()
            .create();

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        String query = ex.getRequestURI().getQuery();

        try {
            if (path.equals("/movies") && method.equalsIgnoreCase("GET")) {
                if (query != null && query.startsWith("year=")) {
                    int year = Integer.parseInt(query.split("=")[1]);
                    List<Movie> moviesByYear = store.getByYear(year);
                    sendJson(ex, 200, gson.toJson(moviesByYear));
                } else {
                    sendJson(ex, 200, gson.toJson(store.getAll()));
                }
            } else if (path.equals("/movies") && method.equalsIgnoreCase("POST")) {
                InputStream is = ex.getRequestBody();
                String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                JsonObject json = JsonParser.parseString(body).getAsJsonObject();

                if (!json.has("title") || json.get("title").getAsString().isBlank()) {
                    ErrorResponse error = new ErrorResponse(
                            "Validation Failed",
                            List.of("Поле 'title' не должно быть пустым")
                    );
                    sendJson(ex, 422, gson.toJson(error));
                    return;
                }

                int year = json.has("year") ? json.get("year").getAsInt() : 0;
                Movie movie = store.add(json.get("title").getAsString(), year);
                sendJson(ex, 201, gson.toJson(movie));

            } else if (path.matches("/movies/\\d+")) {
                int id = Integer.parseInt(path.substring(path.lastIndexOf("/") + 1));

                if (method.equalsIgnoreCase("GET")) {
                    Optional<Movie> movie = store.getById(id);
                    if (movie.isPresent()) {
                        sendJson(ex, 200, gson.toJson(movie.get()));
                    } else {
                        ErrorResponse error = new ErrorResponse(

                                "Not Found",
                                List.of("Фильм с id=" + id + " не найден")
                        );
                        sendJson(ex, 404, gson.toJson(error));
                    }
                } else if (method.equalsIgnoreCase("DELETE")) {
                    boolean deleted = store.delete(id);
                    if (deleted) {
                        sendNoContent(ex);
                    } else {
                        ErrorResponse error = new ErrorResponse(
                                "Not Found",
                                List.of("Фильм с id=" + id + " не найден")
                        );
                        sendJson(ex, 404, gson.toJson(error));
                    }
                } else {
                    ex.sendResponseHeaders(405, -1); // Method Not Allowed
                }
            } else {
                ex.sendResponseHeaders(404, -1); // Not Found
            }
        } catch (Exception e) {
            ErrorResponse error = new ErrorResponse(
                    "Internal Server Error",
                    List.of(e.getMessage())
            );
            sendJson(ex, 500, gson.toJson(error));
        }
    }
}
