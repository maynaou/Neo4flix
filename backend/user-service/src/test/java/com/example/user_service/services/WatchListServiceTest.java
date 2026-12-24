package com.example.user_service.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

import com.example.user_service.dto.WatchListResponse;
import com.example.user_service.exception.MovieNotFoundException;
import com.example.user_service.repository.WatchListRepository;

@ExtendWith(MockitoExtension.class)
class WatchListServiceTest {

    @Mock
    private WatchListRepository watchListRepository;
    @InjectMocks
    private WatchListService watchListService;

    @Test
    void getMoviesUsesSafePagination() {
        WatchListResponse movie = new WatchListResponse("m1", "Arrival", 2016, null, List.of("Sci-Fi"));
        when(watchListRepository.findMovies(eq("u1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(movie), PageRequest.of(0, 100), 1));

        var response = watchListService.getMovies("u1", -1, 500);

        assertEquals(List.of(movie), response.content());
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(watchListRepository).findMovies(eq("u1"), captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(100, captor.getValue().getPageSize());
    }

    @Test
    void getMovieIdsDelegatesToRepository() {
        when(watchListRepository.findMovieIds("u1")).thenReturn(List.of("m1", "m2"));

        assertEquals(List.of("m1", "m2"), watchListService.getMovieIds("u1"));
    }

    @Test
    void addMovieThrowsWhenMovieIsNotFound() {
        when(watchListRepository.addMovie("u1", "missing")).thenReturn(Optional.empty());

        assertThrows(MovieNotFoundException.class,
                () -> watchListService.addMovie("u1", "missing"));
    }

    @Test
    void addAndRemoveMovieDelegateToRepository() {
        when(watchListRepository.addMovie("u1", "m1")).thenReturn(Optional.of(true));

        watchListService.addMovie("u1", "m1");
        watchListService.removeMovie("u1", "m1");

        verify(watchListRepository).addMovie("u1", "m1");
        verify(watchListRepository).removeMovie("u1", "m1");
    }
}
