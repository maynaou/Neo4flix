package com.example.user_service.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.example.user_service.dto.AuthResponse;
import com.example.user_service.dto.MeResponse;
import com.example.user_service.dto.RegisterRequest;
import com.example.user_service.dto.UpdateMeRequest;
import com.example.user_service.entities.Auth;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "username", expression = "java(request.getUsername().trim())")
    @Mapping(target = "email", expression = "java(request.getEmail().trim())")
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "role", expression = "java(Role.USER)")
    @Mapping(target = "twoFactorEnabled", ignore = true)
    @Mapping(target = "twoFactorSecret", ignore = true)
    Auth toEntity(RegisterRequest request);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "username", qualifiedByName = "trim")
    @Mapping(target = "email", qualifiedByName = "trim")
    @Mapping(target = "password", ignore = true)
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "twoFactorEnabled", ignore = true)
    @Mapping(target = "twoFactorSecret", ignore = true)
    void updateEntity(UpdateMeRequest request, @MappingTarget Auth user);

    @Named("trim")
    default String trim(String value) {
        return value == null ? null : value.trim();
    }


    MeResponse toMeResponse(Auth user);

    AuthResponse toAuthResponse(String accessToken, String refreshToken);

}
