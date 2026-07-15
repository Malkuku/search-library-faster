package com.kat.common.domain;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.Data;

@Data
public class PageQuery {
    private Integer pageNum = 1;  // 默认第一页
    private Integer pageSize = 10; // 默认每页10条

    /**
     * 将通用的 PageQuery 转换为 MyBatis-Plus 的 Page 对象
     */
    public <T> Page<T> toMpPage() {
        return new Page<>(this.pageNum, this.pageSize);
    }
}
