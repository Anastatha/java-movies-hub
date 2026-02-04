package ru.practicum.moviehub.http;

public final class HttpConstants {
    private HttpConstants() {
    }

    public static final String MOVIES_PATH = "/movies";
    public static final String MOVIE_BY_ID_PATH_REGEX = "/movies/\\d+";

    public static final String GET = "GET";
    public static final String POST = "POST";
    public static final String DELETE = "DELETE";

    public static final String YEAR_QUERY_PARAM = "year";

    public static final int OK = 200;
    public static final int NOT_FOUND = 404;
    public static final int METHOD_NOT_ALLOWED = 405;
    public static final int UNPROCESSABLE_ENTITY = 422;
    public static final int INTERNAL_SERVER_ERROR = 500;
}
