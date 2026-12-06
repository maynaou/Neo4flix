package com.example.movie_service.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.example.movie_service.dto.MovieRequest;
import com.example.movie_service.dto.MovieResponse;
import com.example.movie_service.entities.Movie;
import com.example.movie_service.exception.MovieAlreadyExistsException;
import com.example.movie_service.exception.MovieNotFoundException;
import com.example.movie_service.mappers.MovieMapper;
import com.example.movie_service.repository.MovieRepository;

@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final MovieMapper movieMapper;

    public MovieService(MovieRepository movieRepository, MovieMapper movieMapper) {
        this.movieRepository = movieRepository;
        this.movieMapper = movieMapper;
    }

    public List<MovieResponse> getAll() {
        Sort sort = Sort.by("title").ascending().and(Sort.by("id").ascending());
        return movieRepository.findAll(sort).stream()
                .map(movieMapper::toResponse)
                .toList();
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
}
