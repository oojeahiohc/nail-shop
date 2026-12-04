package com.nailshop.mapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface EnvironmentMapper {

    String databaseName();
}