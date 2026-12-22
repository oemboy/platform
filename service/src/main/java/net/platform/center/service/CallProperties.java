
package net.platform.center.service;

import java.util.HashMap;
import java.util.Map;

import org.apache.commons.collections4.MapUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpMethod;
import lombok.Data;

/**
 * @author jack
 * @since 2021/8/26 16:45
 */

@Data
@ConfigurationProperties(prefix = CallProperties.CALL_PREFIX)
public class CallProperties {
    public static final String CALL_PREFIX = "call";

    private Map<String, CallInfo> config;

    private Map<String, String> defaultHeader;

    @Data
    public static class CallInfo {
        private String url;

        private HttpMethod method = HttpMethod.POST;

        private Map<String, String> header;

        private Map<String, Object> uriVariables = new HashMap<>(32);
    }

    /**
     * url配置可读参数, 其它content-type等可以利用配置文件, 否则走默认
     *
     * @param serviceName 调用标识
     * @return CallInfo
     */
    public CallInfo getCallInfo(String serviceName) {
        CallInfo callInfo = MapUtils.emptyIfNull(config).get(serviceName);
        if (callInfo == null) {
            callInfo = new CallInfo();
        }
        return callInfo;
    }
}
