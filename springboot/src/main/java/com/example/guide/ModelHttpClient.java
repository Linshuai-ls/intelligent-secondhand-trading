package com.example.guide;

import java.io.IOException;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okio.BufferedSink;

/** 允许发送前切换连接地址；请求开始发送后不自动重放正文。 */
final class ModelHttpClient {
    private ModelHttpClient() {}

    static OkHttpClient create() {
        return new OkHttpClient.Builder()
                .retryOnConnectionFailure(true)
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor(chain -> {
                    RequestBody original = chain.request().body();
                    if (original == null) return chain.proceed(chain.request());
                    RequestBody once = new RequestBody() {
                        @Override public okhttp3.MediaType contentType() { return original.contentType(); }
                        @Override public long contentLength() throws IOException { return original.contentLength(); }
                        @Override public void writeTo(BufferedSink sink) throws IOException { original.writeTo(sink); }
                        @Override public boolean isOneShot() { return true; }
                    };
                    return chain.proceed(chain.request().newBuilder().method(chain.request().method(), once).build());
                }).build();
    }
}
