
package net.platform.center.service;

import static net.platform.center.exception.ExceptionEnum.ERR_PARAM_VALID;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import net.platform.center.exception.BusinessException;

/**
 * @author bing zi
 * @since 2021/8/29
 */
@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(CallProperties.class)
public class CallService {

    private final Consumer<RemoteReq> mapGetMethodParam = remoteReq -> {
        if (remoteReq.getHttpEntity() == null || HttpMethod.GET != remoteReq.getMethod()) {
            return;
        }
        Object body = remoteReq.getHttpEntity().getBody();
        if (body == null) {
            return;
        }
        remoteReq.getUriVariables().putAll(castHashMap(body, String.class, Object.class));
        remoteReq.setHttpEntity(new HttpEntity<>(null, remoteReq.getHeaders()));
    };

    private final CallProperties callProperties;

    private final RestClient restClient;

    private final RestClient proxyRestClient;

    public CallService(CallProperties callProperties, @Qualifier("restClient") RestClient restClient,
        @Qualifier("proxyRestClient") RestClient proxyRestClient) {
        this.callProperties = callProperties;
        this.restClient = restClient;
        this.proxyRestClient = proxyRestClient;
    }

    public <T> ResponseEntity<T> callService(String serviceName, Object reqObj, Class<T> rspType) {
        return callService(serviceName, reqObj, rspType, null);
    }

    public <T> ResponseEntity<T> callService(String serviceName, Object reqObj, Class<T> rspType,
        Consumer<RemoteReq> beforeSend) {
        return doCallRemote(restClient, prepareRemoteReq(serviceName, reqObj, beforeSend), rspType);
    }

    @NonNull
    public <T> ResponseEntity<T> getService(String serviceName, Object reqObj, Class<T> rspType) {
        return callService(serviceName, reqObj, rspType, mapGetMethodParam);
    }

    public <T> ResponseEntity<T> proxyCallService(String serviceName, Object reqObj, Class<T> rspType) {
        return proxyCallService(serviceName, reqObj, rspType, null);
    }

    public <T> ResponseEntity<T> proxyCallService(String serviceName, Object reqObj, Class<T> rspType,
        Consumer<RemoteReq> beforeSend) {
        return doCallRemote(proxyRestClient, prepareRemoteReq(serviceName, reqObj, beforeSend), rspType);
    }

    public <T> ResponseEntity<T> proxyGetService(String serviceName, Object reqObj, Class<T> rspType) {
        return proxyCallService(serviceName, reqObj, rspType, mapGetMethodParam);
    }

    private <T> ResponseEntity<T> doCallRemote(RestClient client, RemoteReq remoteReq, Class<T> rspType) {
        HttpMethod method = remoteReq.getMethod();
        Map<String, Object> uriVars = remoteReq.getUriVariables() != null ? remoteReq.getUriVariables() : Map.of();

        var uri = UriComponentsBuilder.fromUriString(remoteReq.getUrl()).buildAndExpand(uriVars).toUri();
        var spec = client.method(method).uri(uri);

        HttpHeaders reqHeaders = remoteReq.getHeaders();
        if (reqHeaders != null && !reqHeaders.isEmpty()) {
            spec = spec.headers(h -> h.addAll(reqHeaders));
        }

        Object body = Optional.ofNullable(remoteReq.getHttpEntity()).map(HttpEntity::getBody).orElse(null);
        if (body != null && (method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH)) {
            spec = spec.body(body);
        }

        return spec.retrieve().toEntity(rspType);
    }

    public <K, V> Map<K, V> mergeMap(Map<K, V> map, Map<K, V> defaultMap) {
        Map<K, V> result = new HashMap<>();
        if (defaultMap != null) {
            result.putAll(defaultMap);
        }
        if (map != null) {
            result.putAll(map);
        }
        return result;
    }

    public RemoteReq prepareRemoteReq(String serviceName, Object reqObj, Consumer<RemoteReq> beforeSend) {
        // 这里需要补从数据库读取配置信息，目前只读取了 yaml
        CallProperties.CallInfo callInfo = callProperties.getCallInfo(serviceName);
        if (Objects.isNull(callInfo) || StringUtils.isBlank(callInfo.getUrl())) {
            log.error("{} 未配置调用信息", serviceName);
            throw new BusinessException(ERR_PARAM_VALID, serviceName + "未配置调用信息");
        }

        Map<String, String> mergedHeader = mergeMap(MapUtils.emptyIfNull(callInfo.getHeader()),
            MapUtils.emptyIfNull(callProperties.getDefaultHeader()));

        HttpHeaders mergeHttpHeaders = new HttpHeaders();
        mergedHeader.forEach((k, v) -> {
            if (k != null && v != null) {
                mergeHttpHeaders.add(k, v);
            }
        });

        RemoteReq remoteReq = RemoteReq.builder()
            .url(callInfo.getUrl())
            .headers(mergeHttpHeaders)
            .method(callInfo.getMethod())
            .httpEntity(new HttpEntity<>(reqObj, mergeHttpHeaders))
            .uriVariables(new HashMap<>(32))
            .build();

        if (Objects.nonNull(beforeSend)) {
            beforeSend.accept(remoteReq);
        }

        log.info("remoteReq调用[{}] 请求头:{} URL:{}", serviceName, remoteReq.getHeaders(), remoteReq.getUrl());
        return remoteReq;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RemoteReq {
        private String url;

        private HttpMethod method;

        private Map<String, Object> uriVariables;

        private HttpHeaders headers;

        private HttpEntity<Object> httpEntity;
    }

    public static <K, V> Map<K, V> castHashMap(Object input, Class<K> keyClass, Class<V> valueClass) {
        Map<K, V> output = new HashMap<>();
        if (input instanceof Map<?, ?> map) {
            map.forEach((key, value) -> {
                if (keyClass.isInstance(key) && (value == null || valueClass.isInstance(value))) {
                    output.put(keyClass.cast(key), valueClass.cast(value));
                }
            });
        }
        return output;
    }
}