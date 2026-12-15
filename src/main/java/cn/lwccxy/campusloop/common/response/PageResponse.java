package cn.lwccxy.campusloop.common.response;

import lombok.Data;

import java.util.List;

/**
 * 分页响应参数工具类
 **/
@Data
public class PageResponse<T> extends Response<List<T>> {

    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 100L;

    private long pageNo; // 当前页码
    private long totalCount; // 总数据量
    private long pageSize; // 每页展示的数据量
    private long totalPage; // 总页数

    /** 构造使用默认页大小的成功分页响应。
     * @param data 当前页数据
     * @param pageNo 当前页码
     * @param totalCount 符合条件的数据总量
     * @param <T> 响应数据类型
     * @return 成功分页响应
     */
    public static <T> PageResponse<T> success(List<T> data, long pageNo, long totalCount) {
        return success(data, pageNo, totalCount, DEFAULT_PAGE_SIZE);
    }

    /** 构造指定页大小的成功分页响应，并将页大小限制在允许范围内。
     * @param data 当前页数据
     * @param pageNo 当前页码
     * @param totalCount 符合条件的数据总量
     * @param pageSize 请求的每页数量
     * @param <T> 响应数据类型
     * @return 成功分页响应
     */
    public static <T> PageResponse<T> success(List<T> data, long pageNo, long totalCount, long pageSize) {
        PageResponse<T> pageResponse = new PageResponse<>();
        pageResponse.setSuccess(true);
        pageResponse.setData(data);
        pageResponse.setPageNo(Math.max(1L, pageNo));
        pageResponse.setTotalCount(totalCount);
        long safePageSize = Math.min(MAX_PAGE_SIZE, Math.max(1L, pageSize));
        pageResponse.setPageSize(safePageSize);
        // 计算总页数
        long totalPage = Math.max(0L, totalCount / safePageSize + (totalCount % safePageSize == 0 ? 0 : 1));
        pageResponse.setTotalPage(totalPage);
        return pageResponse;
    }

    /**
     * 获取总页数
     *
     * @return
     */
    public static long getTotalPage(long totalCount, long pageSize) {
        long safePageSize = Math.min(MAX_PAGE_SIZE, Math.max(1L, pageSize));
        long safeTotal = Math.max(0L, totalCount);
        return safeTotal / safePageSize + (safeTotal % safePageSize == 0 ? 0 : 1);
    }

    /**
     * 计算分页查询的 offset
     * @param pageNo
     * @param pageSize
     * @return
     */
    public static long getOffset(long pageNo, long pageSize) {
        // 如果页码小于 1，默认返回第一页的 offset
        long safePageNo = Math.max(1L, pageNo);
        long safePageSize = Math.min(MAX_PAGE_SIZE, Math.max(1L, pageSize));
        try {
            return Math.multiplyExact(safePageNo - 1, safePageSize);
        } catch (ArithmeticException ignored) {
            return Long.MAX_VALUE;
        }
    }

}
