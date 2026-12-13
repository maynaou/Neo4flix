package com.example.user_service.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.example.user_service.dto.AuthResponse;
import com.example.user_service.dto.ProfileResponse;
import com.example.user_service.dto.RegisterRequest;
import com.example.user_service.dto.UpdateProfileRequest;
import com.example.user_service.entities.Auth;
import com.example.user_service.enums.Role;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "username", expression = "java(request.getUsername().trim())")
    @Mapping(target = "email", expression = "java(request.getEmail().trim())")
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "role", expression = "java(Role.USER)")
    Auth toEntity(RegisterRequest request);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "username", qualifiedByName = "trim")
    @Mapping(target = "email", qualifiedByName = "trim")
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "id", ignore = true)
    void updateEntity(UpdateProfileRequest request, @MappingTarget Auth user);

    @Named("trim")
    default String trim(String value) {
        return value == null ? null : value.trim();
    }

    @Mapping(target = "id", source = "id")
    @Mapping(target = "username", source = "username")
    @Mapping(target = "email", source = "email")
    @Mapping(target = "role", source = "role")
    ProfileResponse toProfileResponse(Auth user);

    AuthResponse toAuthResponse(String accessToken, String refreshToken);

}
