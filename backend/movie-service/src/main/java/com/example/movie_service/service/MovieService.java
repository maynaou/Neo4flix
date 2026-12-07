package com.example.movie_service.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.example.movie_service.dto.MovieRequest;
import com.example.movie_service.dto.MovieResponse;
import com.example.movie_service.dto.MovieSummary;
import com.example.movie_service.dto.PageResponse;
import com.example.movie_service.entities.Movie;
import com.example.movie_service.exception.MovieAlreadyExistsException;
import com.example.movie_service.exception.MovieNotFoundException;
import com.example.movie_service.mappers.MovieMapper;
import com.example.movie_service.repository.MovieRepository;
import com.example.movie_service.repository.MovieSearchRepository;

import org.springframework.data.domain.Pageable;

@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final MovieMapper movieMapper;
    private final MovieSearchRepository movieSearchRepository;

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    public MovieService(MovieRepository movieRepository, MovieMapper movieMapper, MovieSearchRepository movieSearchRepository) {
        this.movieRepository = movieRepository;
        this.movieMapper = movieMapper;
        this.movieSearchRepository = movieSearchRepository;
    }

    public PageResponse<MovieResponse> getAll(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);

        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by("title").ascending().and(Sort.by("id").ascending()));

        Page<MovieResponse> result = movieRepository.findAll(pageable)
                .map(movieMapper::toResponse);

        return PageResponse.from(result);
    }

    public MovieResponse createMovie(MovieRequest request) {
        String title = request.title().trim();
        if (movieRepository.existsByTitleIgnoreCaseAndReleaseYear(title, request.releaseYear())) {
            throw new MovieAlreadyExistsException(title);
        }
        Movie movie = movieMapper.toEntity(request);
        return movieMapper.toResponse(movieRepository.save(movie));
    }

    public MovieResponse getMovieById(String id) {
        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new MovieNotFoundException("Movie not found with id: " + id));
        return movieMapper.toResponse(movie);
    }

    public MovieResponse updateMovie(String id, MovieRequest request) {
        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new MovieNotFoundException("Movie not found with id: " + id));
        String title = request.title().trim();

        // Dans updateMovie
        if (movieRepository.existsByTitleIgnoreCaseAndReleaseYearAndIdNot(title, request.releaseYear(), id)) {
            throw new MovieAlreadyExistsException(title);
        }
        movieMapper.updateEntity(request, movie);
        return movieMapper.toResponse(movieRepository.save(movie));
    }

    public void deleteMovie(String id) {
        Movie movie = movieRepository.findById(id)
                .orElseThrow(() -> new MovieNotFoundException("Movie not found with id: " + id));
        movieRepository.delete(movie);
    }


    public PageResponse<MovieSummary> search(String title, String genre, Integer year, int page, int size) {
    Pageable pageable = PageRequest.of(Math.max(page, 0),
            size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE));

        return PageResponse.from(
            movieSearchRepository.search(clean(title), clean(genre), year, pageable));
    }

private String clean(String value) {
    return (value == null || value.isBlank()) ? null : value.trim();
}
}
