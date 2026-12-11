package com.slrp.venue.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.slrp.common.annotation.RequireRole;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.entity.Category;
import com.slrp.venue.mapper.CategoryMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 品类字典接口。
 * <p>品类是低频变更的字典数据，读多写少，列表接口直接走 Caffeine 缓存即可。</p>
 */
@Tag(name = "品类字典", description = "品类列表（C 端）与维护（管理员）")
@RestController
@RequestMapping("/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryMapper categoryMapper;

    @Operation(summary = "启用中的品类列表", description = "parentId 传 0 或省略则返回顶级品类")
    @GetMapping("/list")
    public Result<List<Category>> list(@RequestParam(required = false) Long parentId) {
        Long pid = parentId == null ? 0L : parentId;
        return Result.success(categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getParentId, pid)
                .eq(Category::getStatus, 1)
                .orderByAsc(Category::getSort)
                .orderByAsc(Category::getId)));
    }

    @Operation(summary = "全部品类（含停用，管理员用）")
    @GetMapping("/all")
    @RequireRole({CommonConstants.ROLE_ADMIN, CommonConstants.ROLE_MERCHANT})
    public Result<List<Category>> all() {
        return Result.success(categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .orderByAsc(Category::getParentId)
                .orderByAsc(Category::getSort)));
    }

    @Operation(summary = "新增 / 修改品类")
    @PostMapping("/save")
    @RequireRole(CommonConstants.ROLE_ADMIN)
    public Result<Long> save(@RequestBody Category category) {
        if (category.getName() == null || category.getName().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "品类名称不能为空");
        }
        if (category.getParentId() == null) {
            category.setParentId(0L);
        }
        if (category.getSort() == null) {
            category.setSort(0);
        }
        if (category.getStatus() == null) {
            category.setStatus(1);
        }
        if (category.getId() == null) {
            categoryMapper.insert(category);
        } else {
            categoryMapper.updateById(category);
        }
        return Result.success(category.getId());
    }

    @Operation(summary = "删除品类（逻辑删除）")
    @DeleteMapping("/{categoryId}")
    @RequireRole(CommonConstants.ROLE_ADMIN)
    public Result<Boolean> delete(@PathVariable Long categoryId) {
        categoryMapper.deleteById(categoryId);
        return Result.success(Boolean.TRUE);
    }
}
