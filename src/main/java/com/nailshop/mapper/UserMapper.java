package com.nailshop.mapper;

import com.nailshop.domain.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {

    User findByUsername(String username);

    long count();

    int insert(
        @Param("username") String username,
        @Param("passwordHash") String passwordHash,
        @Param("name") String name,
        @Param("role") String role
    );
}