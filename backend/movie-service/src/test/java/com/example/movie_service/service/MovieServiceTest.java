package com.example.movie_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.example.movie_service.dto.MovieRequest;
import com.example.movie_service.dto.MovieResponse;
import com.example.movie_service.dto.MovieSummary;
import com.example.movie_service.entities.Movie;
import com.example.movie_service.exception.MovieAlreadyExistsException;
import com.example.movie_service.exception.MovieNotFoundException;
import com.example.movie_service.mappers.MovieMapper;
import com.example.movie_service.repository.MovieRepository;
import com.example.movie_service.repository.MovieSearchRepository;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private MovieRepository movieRepository;
    @Mock
    private MovieMapper movieMapper;
    @Mock
    private MovieSearchRepository movieSearchRepository;
    @InjectMocks
    private MovieService movieService;

    @Test
    void getAllUsesSafePaginationAndMapsMovies() {
        MovieResponse response = new MovieResponse("1", "Arrival", 2016, null, null, null, null, null, null, List.of(), List.of());
        when(movieRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<Movie>(List.of(Movie.builder().id("1").build()), PageRequest.of(0, 20), 1));
        when(movieMapper.toResponse(any(Movie.class))).thenReturn(response);

        var result = movieService.getAll(-2, 500);

        assertEquals(List.of(response), result.content());
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(movieRepository).findAll(pageableCaptor.capture());
        assertEquals(0, pageableCaptor.getValue().getPageNumber());
        assertEquals(100, pageableCaptor.getValue().getPageSize());
    }

    @Test
    void createMovieTrimsTitleAndSavesEntity() {
        MovieRequest request = request("  Arrival  ");
        Movie entity = Movie.builder().title("Arrival").releaseYear(2016).build();
        Movie saved = Movie.builder().id("1").title("Arrival").releaseYear(2016).build();
        MovieResponse response = new MovieResponse("1", "Arrival", 2016, null, null, null, null, null, null, List.of(), List.of());
        when(movieRepository.existsByTitleIgnoreCaseAndReleaseYear("Arrival", 2016)).thenReturn(false);
        when(movieMapper.toEntity(request)).thenReturn(entity);
        when(movieRepository.save(entity)).thenReturn(saved);
        when(movieMapper.toResponse(saved)).thenReturn(response);

        assertEquals(response, movieService.createMovie(request));
    }

    @Test
    void createMovieRejectsDuplicate() {
        MovieRequest request = request("Arrival");
        when(movieRepository.existsByTitleIgnoreCaseAndReleaseYear("Arrival", 2016)).thenReturn(true);

        assertThrows(MovieAlreadyExistsException.class, () -> movieService.createMovie(request));
    }

    @Test
    void getMovieByIdThrowsWhenMissing() {
        when(movieRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(MovieNotFoundException.class, () -> movieService.getMovieById("missing"));
    }

    @Test
    void updateMovieUpdatesAndSavesExistingMovie() {
        MovieRequest request = request("  Blade Runner  ");
        Movie movie = Movie.builder().id("1").title("Old").releaseYear(1982).build();
        Movie saved = Movie.builder().id("1").title("Blade Runner").releaseYear(2016).build();
        MovieResponse response = new MovieResponse("1", "Blade Runner", 2016, null, null, null, null, null, null, List.of(), List.of());
        when(movieRepository.findById("1")).thenReturn(Optional.of(movie));
        when(movieRepository.existsByTitleIgnoreCaseAndReleaseYearAndIdNot("Blade Runner", 2016, "1")).thenReturn(false);
        when(movieRepository.save(movie)).thenReturn(saved);
        when(movieMapper.toResponse(saved)).thenReturn(response);

        assertEquals(response, movieService.updateMovie("1", request));
        verify(movieMapper).updateEntity(request, movie);
    }

    @Test
    void deleteMovieDeletesExistingMovie() {
        Movie movie = Movie.builder().id("1").title("Arrival").build();
        when(movieRepository.findById("1")).thenReturn(Optional.of(movie));

        movieService.deleteMovie("1");

        verify(movieRepository).delete(movie);
    }

    @Test
    void searchTrimsFiltersAndReturnsPage() {
        MovieSummary summary = new MovieSummary("1", "Arrival", 2016, null, List.of("Sci-Fi"));
        var page = new PageImpl<>(List.of(summary), PageRequest.of(1, 20), 21);
        when(movieSearchRepository.search("Arrival", "Sci-Fi", 2016, PageRequest.of(1, 20)))
                .thenReturn(page);

        var result = movieService.search("  Arrival ", " Sci-Fi ", 2016, 1, 20);

        assertEquals(List.of(summary), result.content());
        assertEquals(21, result.totalElements());
    }

    private MovieRequest request(String title) {
        return new MovieRequest(title, 2016, null, null, null, null, null, null, List.of(), List.of());
    }
}
