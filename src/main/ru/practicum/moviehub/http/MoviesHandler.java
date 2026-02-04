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

import static ru.practicum.moviehub.http.HttpConstants.*;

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
            if (path.equals(MOVIES_PATH)) {

                if (method.equalsIgnoreCase(GET)) {
                    if (query != null && query.startsWith(YEAR_QUERY_PARAM + "=")) {
                        int year = Integer.parseInt(query.split("=")[1]);
                        sendJson(ex, OK, gson.toJson(store.getByYear(year)));
                    } else {
                        sendJson(ex, OK, gson.toJson(store.getAll()));
                    }
                } else if (method.equalsIgnoreCase(POST)) {
                    InputStream is = ex.getRequestBody();
                    String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    JsonObject json = JsonParser.parseString(body).getAsJsonObject();

                    if (!json.has("title") || json.get("title").getAsString().isBlank()) {
                        ErrorResponse error = new ErrorResponse(
                                "Validation Failed",
                                List.of("Поле 'title' не должно быть пустым")
                        );
                        sendJson(ex, UNPROCESSABLE_ENTITY, gson.toJson(error));
                        return;
                    }
                    int year = json.has("year") ? json.get("year").getAsInt() : 0;
                    Movie movie = store.add(json.get("title").getAsString(), year);
                    sendJson(ex, OK, gson.toJson(movie));

                } else {
                    ex.sendResponseHeaders(METHOD_NOT_ALLOWED, -1);
                }
                return;
            }
            if (path.matches(MOVIE_BY_ID_PATH_REGEX)) {
                int id = Integer.parseInt(path.substring(path.lastIndexOf("/") + 1));

                if (method.equalsIgnoreCase(GET)) {
                    Optional<Movie> movie = store.getById(id);
                    if (movie.isPresent()) {
                        sendJson(ex, OK, gson.toJson(movie.get()));
                    } else {
                        ErrorResponse error = new ErrorResponse(
                                "Not Found",
                                List.of("Фильм с id = " + id + " не найден")
                        );
                        sendJson(ex, NOT_FOUND, gson.toJson(error));
                    }
                } else if (method.equalsIgnoreCase(DELETE)) {
                    if (store.delete(id)) {
                        sendNoContent(ex);
                    } else {
                        ErrorResponse error = new ErrorResponse(
                                "Not Found",
                                List.of("Фильм с id = " + id + " не найден")
                        );
                        sendJson(ex, NOT_FOUND, gson.toJson(error));
                    }
                } else {
                    ex.sendResponseHeaders(METHOD_NOT_ALLOWED, -1);
                }
                return;
            }
            ex.sendResponseHeaders(NOT_FOUND, -1);

        } catch (Exception e) {
            ErrorResponse error = new ErrorResponse(
                    "Internal Server Error",
                    List.of(e.getMessage())
            );
            sendJson(ex, INTERNAL_SERVER_ERROR, gson.toJson(error));
        }
    }
}
