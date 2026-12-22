package com.example.user_service.exception;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {
        private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<Map<String, String>> handleValidationErrors(
                        MethodArgumentNotValidException ex) {

                Map<String, String> errors = new HashMap<>();

                ex.getBindingResult()
                                .getFieldErrors()
                                .forEach(error -> errors.put(error.getField(), error.getDefaultMessage()));

                return ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)
                                .body(errors);
        }

        @ExceptionHandler(UserAlreadyExistsException.class)
        public ResponseEntity<ApiError> handleUsernameExists(UserAlreadyExistsException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(new ApiError("USER_TAKEN", ex.getMessage()));
        }

        @ExceptionHandler(InvalidRefreshTokenException.class)
        public ResponseEntity<ApiError> handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
                return ResponseEntity
                                .status(HttpStatus.UNAUTHORIZED)
                                .body(new ApiError("UNAUTHORIZED", ex.getMessage()));
        }

        @ExceptionHandler(UserNotFoundException.class)
        public ResponseEntity<ApiError> handleUserNotFound(UserNotFoundException ex) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(new ApiError("USER_NOT_FOUND", ex.getMessage()));
        }

        @ExceptionHandler(MovieNotFoundException.class)
        public ResponseEntity<ApiError> handleMovieNotFound(MovieNotFoundException ex) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(new ApiError("MOVIE_NOT_FOUND", ex.getMessage()));
        }

        @ExceptionHandler(InvalidCurrentPasswordException.class)
        public ResponseEntity<ApiError> handleInvalidCurrentPassword(InvalidCurrentPasswordException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(new ApiError("INVALID_CURRENT_PASSWORD", ex.getMessage()));
        }

        @ExceptionHandler(WeakPasswordException.class)
        public ResponseEntity<ApiError> handleWeakPassword(WeakPasswordException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(new ApiError("WEAK_PASSWORD", ex.getMessage()));
        }

        @ExceptionHandler(AuthenticationException.class)
        public ResponseEntity<ApiError> handleAuthenticationFailure(AuthenticationException ex) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                                .body(new ApiError("UNAUTHORIZED",
                                                "Identifiant ou mot de passe invalide."));
        }
        @ExceptionHandler(TwoFactorException.class)
        public ResponseEntity<ApiError> handleTwoFactor(TwoFactorException ex) {
                return ResponseEntity.status(ex.getStatus())
                                .body(new ApiError(ex.getCode(), ex.getMessage()));
        }

        // @ExceptionHandler(AuthenticationException.class)
        // public ResponseEntity<ApiError> handleAuthenticationFailure(AuthenticationException ex) {
        //         return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        //                         .body(new ApiError("UNAUTHORIZED",
        //                                         "Identifiant ou mot de passe invalide."));
        // }

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                                .body(new ApiError("FORBIDDEN",
                                                "Vous n'avez pas les droits nécessaires pour effectuer cette action."));
        }

        @ExceptionHandler(ConstraintViolationException.class)
        public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(new ApiError("CONSTRAINT_VIOLATION",
                                                "Un ou plusieurs paramètres sont invalides."));
        }

        @ExceptionHandler(MethodArgumentTypeMismatchException.class)
        public ResponseEntity<ApiError> handleArgumentTypeMismatch(MethodArgumentTypeMismatchException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(new ApiError("INVALID_PARAMETER",
                                                "Le paramètre '%s' a un format invalide.".formatted(ex.getName())));
        }

        @ExceptionHandler(HttpMessageNotReadableException.class)
        public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException ex) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(new ApiError("INVALID_REQUEST_BODY",
                                                "Le corps de la requête est invalide ou mal formé."));
        }

        @ExceptionHandler(DataIntegrityViolationException.class)
        public ResponseEntity<ApiError> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(new ApiError("DATA_INTEGRITY_VIOLATION",
                                                "La requête entre en conflit avec les données existantes."));
        }

        @ExceptionHandler(NoResourceFoundException.class)
        public ResponseEntity<ApiError> handleNoResourceFound(NoResourceFoundException ex) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                                .body(new ApiError("NOT_FOUND", "Ressource introuvable."));
        }

        @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
        public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
                return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                                .body(new ApiError("METHOD_NOT_ALLOWED",
                                                "Méthode HTTP non supportée pour cette ressource."));
        }

        @ExceptionHandler(Exception.class)
        public ResponseEntity<ApiError> handleUnexpectedException(Exception ex) {
                LOGGER.error("Unexpected error while processing request", ex);
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(new ApiError("INTERNAL_SERVER_ERROR",
                                                "Une erreur interne est survenue."));
        }
}
