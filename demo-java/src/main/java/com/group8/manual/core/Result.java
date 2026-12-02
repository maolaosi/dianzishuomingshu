package com.group8.manual.core;

/**
 * 统一模块接口契约（说明书 2.4）：所有服务方法返回 Result&lt;T&gt;。
 * 成功 {ok:true, data, releaseId}；失败 {ok:false, error:{code, message, retryable}}。
 */
public record Result<T>(boolean ok, T data, ApiError error, String releaseId) {

    public static <T> Result<T> ok(T data, String releaseId) {
        return new Result<>(true, data, null, releaseId);
    }

    public static <T> Result<T> fail(String code, String message, boolean retryable) {
        return new Result<>(false, null, new ApiError(code, message, retryable), null);
    }

    /** 统一错误码 */
    public record ApiError(String code, String message, boolean retryable) {
        public static final String CONTENT_LOAD_FAILED = "CONTENT_LOAD_FAILED";
        public static final String NOT_FOUND = "NOT_FOUND";
        public static final String EMPTY_QUERY = "EMPTY_QUERY";
    }
}
