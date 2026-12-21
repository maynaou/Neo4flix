package com.example.user_service.web;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.user_service.dto.PageResponse;
import com.example.user_service.dto.TwoFactorCodeRequest;
import com.example.user_service.dto.TwoFactorSetupResponse;
import com.example.user_service.dto.TwoFactorStatusResponse;
import com.example.user_service.dto.UpdateMeRequest;
import com.example.user_service.dto.WatchListResponse;
import com.example.user_service.dto.MeResponse;
import com.example.user_service.services.ProfileService;
import com.example.user_service.services.WatchListService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/me")
@Validated
public class MeController {

    private final ProfileService profileService;
    private final WatchListService watchListService;

    public MeController(ProfileService profileService, WatchListService watchListService) {
        this.profileService = profileService;
        this.watchListService = watchListService;
    }

    @GetMapping
    public ResponseEntity<MeResponse> getMe(@AuthenticationPrincipal String userId) {
        return ResponseEntity.ok(profileService.getMe(userId));
    }

    @PutMapping
    public ResponseEntity<MeResponse> updateMe(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid UpdateMeRequest request) {
        return ResponseEntity.ok(profileService.updateMe(userId, request));
    }

    @DeleteMapping
    @PreAuthorize("hasRole('USER') and @userSecurity.userExists(authentication.name)")
    public ResponseEntity<Void> deleteMe(@AuthenticationPrincipal String userId) {
        profileService.deleteMe(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/2fa")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<TwoFactorStatusResponse> getTwoFactorStatus(
            @AuthenticationPrincipal String userId) {
        return ResponseEntity.ok(profileService.getTwoFactorStatus(userId));
    }

    @PostMapping("/2fa/setup")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<TwoFactorSetupResponse> setupTwoFactor(
            @AuthenticationPrincipal String userId) {
        return ResponseEntity.ok(profileService.setupTwoFactor(userId));
    }

    @PostMapping("/2fa/enable")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<TwoFactorStatusResponse> enableTwoFactor(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid TwoFactorCodeRequest request) {
        return ResponseEntity.ok(profileService.enableTwoFactor(userId, request.code()));
    }

    @PostMapping("/2fa/disable")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<TwoFactorStatusResponse> disableTwoFactor(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid TwoFactorCodeRequest request) {
        return ResponseEntity.ok(profileService.disableTwoFactor(userId, request.code()));
    }

    @GetMapping("/watchlist")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<PageResponse<WatchListResponse>> getWatchList(
            @AuthenticationPrincipal String userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(watchListService.getMovies(userId, page, size));
    }

    @GetMapping("/watchlist/ids")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<List<String>> getWatchListIds(@AuthenticationPrincipal String userId) {
        return ResponseEntity.ok(watchListService.getMovieIds(userId));
    }

    @PutMapping("/watchlist/{movieId}")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<Void> addToWatchList(
            @AuthenticationPrincipal String userId,
            @PathVariable String movieId) {
        watchListService.addMovie(userId, movieId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/watchlist/{movieId}")
    @PreAuthorize("@userSecurity.userExists(authentication.name)")
    public ResponseEntity<Void> removeFromWatchList(
            @AuthenticationPrincipal String userId,
            @PathVariable String movieId) {
        watchListService.removeMovie(userId, movieId);
        return ResponseEntity.noContent().build();
    }
}
