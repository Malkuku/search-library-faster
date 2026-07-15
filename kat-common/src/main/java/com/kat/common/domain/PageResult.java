package com.kat.common.domain;

import lombok.Data;

import java.util.List;

@Data
public class PageResult<T> {
    private Long total;       // 总记录数
    private List<T> list;  // 当前页的数据列表

    // 构造方法
    public PageResult(Long total, List<T> records) {
        this.total = total;
        this.list = records;
    }
}
