package com.algolevel.user.mapper;

import com.algolevel.user.dto.UserAuthSnapshot;
import com.algolevel.user.dto.UserSummary;
import com.algolevel.user.entity.RoleEntity;
import com.algolevel.user.entity.UserEntity;
import java.util.Set;
import java.util.stream.Collectors;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "roles", source = "roles", qualifiedByName = "mapRoleNames")
    UserSummary toSummary(UserEntity entity);

    @Mapping(target = "roles", source = "roles", qualifiedByName = "mapRoleNames")
    UserAuthSnapshot toAuthSnapshot(UserEntity entity);

    @Named("mapRoleNames")
    default Set<String> mapRoleNames(Set<RoleEntity> roles) {
        if (roles == null) {
            return Set.of();
        }
        return roles.stream().map(RoleEntity::getName).collect(Collectors.toUnmodifiableSet());
    }
}
