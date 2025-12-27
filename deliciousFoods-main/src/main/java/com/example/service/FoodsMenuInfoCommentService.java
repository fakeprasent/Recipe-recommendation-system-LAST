package com.example.service;

import com.example.exception.CustomException;
import com.example.dao.FoodsMenuInfoCommentDao;
import org.springframework.stereotype.Service;
import com.example.entity.FoodsMenuInfoComment;
import com.example.entity.Account;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

@Service
public class FoodsMenuInfoCommentService {

    @Resource
    private FoodsMenuInfoCommentDao foodsMenuInfoCommentDao;

    public FoodsMenuInfoComment add(FoodsMenuInfoComment commentInfo, HttpServletRequest request) {
        Account user = (Account) request.getSession().getAttribute("user");
        if (user == null) {
            throw new CustomException("1001", "请先登录！");
        }
        commentInfo.setName(user.getName());
        commentInfo.setTime(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        foodsMenuInfoCommentDao.insertSelective(commentInfo);
        return commentInfo;
    }

    public void delete(Long id) {
        foodsMenuInfoCommentDao.deleteByPrimaryKey(id);
    }

    public void update(FoodsMenuInfoComment commentInfo) {
        commentInfo.setTime(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        foodsMenuInfoCommentDao.updateByPrimaryKeySelective(commentInfo);
    }

    public FoodsMenuInfoComment findById(Long id) {
        return foodsMenuInfoCommentDao.selectByPrimaryKey(id);
    }

    public List<FoodsMenuInfoComment> findAll() {
        return foodsMenuInfoCommentDao.selectAll();
    }

    public List<FoodsMenuInfoComment> findByForeignId(Long id) {
        return foodsMenuInfoCommentDao.findByForeignId(id);
    }
}

