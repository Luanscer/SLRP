package com.slrp.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.user.entity.Favorite;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FavoriteMapper extends BaseMapper<Favorite> {
}
