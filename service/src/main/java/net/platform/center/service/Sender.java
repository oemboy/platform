
package net.platform.center.service;

import java.util.function.Consumer;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/**
 * @author bing zi
 * @since 2022/2/7 9:13
 */
public interface Sender {
    /**
     * 发送请求
     *
     * @param requestInfo 请求信息
     * @param clazz 返回类型
     * @return 返回对象
     */
    <T> ResponseEntity<T> callRemote(CallService.RemoteReq requestInfo, Class<T> clazz);

    /**
     * 填充请求信息
     *
     * @param serviceName 请url配置
     * @param beforeSend consumer
     * @param reqObj 请求对象
     * @param headers 请求头
     */
    void fillRequestInfo(String serviceName, Object reqObj, Consumer<CallService.RemoteReq> beforeSend,
        HttpHeaders headers);
}
