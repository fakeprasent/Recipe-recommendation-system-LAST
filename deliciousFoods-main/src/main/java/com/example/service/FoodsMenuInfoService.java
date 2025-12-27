package com.example.service;

import cn.hutool.core.collection.CollectionUtil;
import com.example.dao.CollectInfoDao;
import com.example.dao.FoodsMenuInfoDao;
import com.example.dao.PraiseInfoDao;
import com.example.entity.FoodsMenuInfo;
import com.example.vo.FoodsMenuInfoVo;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Comparator;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class FoodsMenuInfoService {

    @Resource
    private FoodsMenuInfoDao foodsMenuInfoDao;
    @Resource
    private PraiseInfoDao praiseInfoDao;
    @Resource
    private CollectInfoDao collectInfoDao;

    public FoodsMenuInfo add(FoodsMenuInfo info) {
        // 保护性截断：防止 method 字段过长导致写库失败（数据库列可能是 varchar），
        // 截断长度设置为 65535（TEXT 最大安全长度），如需长期保存完整内容请调整数据库列为 TEXT/LONGTEXT
        if (info != null && info.getMethod() != null) {
            String method = info.getMethod();
            if (method.length() > 65535) {
                info.setMethod(method.substring(0, 65535));
            }
        }
        foodsMenuInfoDao.insertSelective(info);
        return info;
    }

    public void delete(Long id) {
        foodsMenuInfoDao.deleteByPrimaryKey(id);
    }

    public void update(FoodsMenuInfo info) {
        foodsMenuInfoDao.updateByPrimaryKeySelective(info);
    }

    public FoodsMenuInfoVo findById(Long id) {
        List<FoodsMenuInfoVo> list = foodsMenuInfoDao.findByNameAndId(null, id, null);
        if (!CollectionUtil.isEmpty(list)) {
            FoodsMenuInfoVo foodsMenuInfoVo = list.get(0);
            Integer count = praiseInfoDao.count(null, id);
            foodsMenuInfoVo.setPraiseCount(count);

            Integer collectCount = collectInfoDao.count(null, id);
            foodsMenuInfoVo.setCollectCount(collectCount);
            return foodsMenuInfoVo;
        }
        return new FoodsMenuInfoVo();
    }

    public List<FoodsMenuInfoVo> findAll() {
        return foodsMenuInfoDao.findByNameAndId("all", null, null);
    }

    public PageInfo<FoodsMenuInfoVo> findPage(String name, Long classifyId, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<FoodsMenuInfoVo> info = foodsMenuInfoDao.findByNameAndId(name, null, classifyId);
        for (FoodsMenuInfoVo foodsMenuInfoVo : info) {
            Long id = foodsMenuInfoVo.getId();
            Integer count = praiseInfoDao.count(null, id);
            foodsMenuInfoVo.setPraiseCount(count);

            Integer collectCount = collectInfoDao.count(null, id);
            foodsMenuInfoVo.setCollectCount(collectCount);
        }
        // 按点赞数排序
        info = info.stream().sorted(Comparator.comparing(FoodsMenuInfoVo::getPraiseCount).reversed()).collect(Collectors.toList());
        return PageInfo.of(info);
    }

    public PageInfo<FoodsMenuInfoVo> findPageByUser(String name, String username, Integer level, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<FoodsMenuInfoVo> info = foodsMenuInfoDao.findByNameAndUser(name, username, level);
        return PageInfo.of(info);
    }

    /**
     * 根据多个食材名称进行菜谱匹配（所有食材都命中才算匹配），并按点赞数从高到低排序
     */
    public List<FoodsMenuInfoVo> matchByMaterials(List<String> materials) {
        if (materials == null || materials.isEmpty()) {
            return Collections.emptyList();
        }
        List<FoodsMenuInfoVo> info = foodsMenuInfoDao.findByMaterials(materials);
        for (FoodsMenuInfoVo foodsMenuInfoVo : info) {
            Long id = foodsMenuInfoVo.getId();
            Integer count = praiseInfoDao.count(null, id);
            foodsMenuInfoVo.setPraiseCount(count);

            Integer collectCount = collectInfoDao.count(null, id);
            foodsMenuInfoVo.setCollectCount(collectCount);
        }
        return info.stream().sorted(Comparator.comparing(FoodsMenuInfoVo::getPraiseCount).reversed()).collect(Collectors.toList());
    }

    /**
     * 随机获取指定数量的菜谱，用于首页“每日推荐”
     */
    public List<FoodsMenuInfoVo> findRandom(Integer size) {
        int limit = (size == null || size <= 0) ? 8 : size;
        // 查询全部菜谱
        List<FoodsMenuInfoVo> info = foodsMenuInfoDao.findByNameAndId("all", null, null);
        for (FoodsMenuInfoVo foodsMenuInfoVo : info) {
            Long id = foodsMenuInfoVo.getId();
            Integer count = praiseInfoDao.count(null, id);
            foodsMenuInfoVo.setPraiseCount(count);

            Integer collectCount = collectInfoDao.count(null, id);
            foodsMenuInfoVo.setCollectCount(collectCount);
        }
        // 打乱顺序
        Collections.shuffle(info);
        if (info.size() > limit) {
            return info.subList(0, limit);
        }
        return info;
    }
}
