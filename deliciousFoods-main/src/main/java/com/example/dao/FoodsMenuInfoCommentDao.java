package com.example.dao;

import com.example.entity.FoodsMenuInfoComment;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;
import tk.mybatis.mapper.common.Mapper;

import java.util.List;

@Repository
public interface FoodsMenuInfoCommentDao extends Mapper<FoodsMenuInfoComment> {
    List<FoodsMenuInfoComment> findByForeignId(@Param("id") Long id);
}

