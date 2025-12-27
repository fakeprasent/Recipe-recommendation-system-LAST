package com.example.controller;

import com.example.common.Result;
import com.example.entity.FoodsMenuInfoComment;
import com.example.service.FoodsMenuInfoCommentService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.List;

@RestController
@RequestMapping(value = "/foodsMenuInfoComment")
public class FoodsMenuInfoCommentController {
    @Resource
    private FoodsMenuInfoCommentService foodsMenuInfoCommentService;

    @PostMapping
    public Result<FoodsMenuInfoComment> add(@RequestBody FoodsMenuInfoComment commentInfo, HttpServletRequest request) {
        foodsMenuInfoCommentService.add(commentInfo, request);
        return Result.success(commentInfo);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        foodsMenuInfoCommentService.delete(id);
        return Result.success();
    }

    @PutMapping
    public Result<Void> update(@RequestBody FoodsMenuInfoComment commentInfo) {
        foodsMenuInfoCommentService.update(commentInfo);
        return Result.success();
    }

    @GetMapping("/{id}")
    public Result<FoodsMenuInfoComment> detail(@PathVariable Long id) {
        FoodsMenuInfoComment commentInfo = foodsMenuInfoCommentService.findById(id);
        return Result.success(commentInfo);
    }

    @GetMapping
    public Result<List<FoodsMenuInfoComment>> all() {
        return Result.success(foodsMenuInfoCommentService.findAll());
    }

    @GetMapping("/findByForeignId/{id}")
    public Result<List<FoodsMenuInfoComment>> findByForeignId(@PathVariable Long id) {
        return Result.success(foodsMenuInfoCommentService.findByForeignId(id));
    }
}

