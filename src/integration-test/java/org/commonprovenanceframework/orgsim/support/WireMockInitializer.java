package org.commonprovenanceframework.orgsim.support;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

public class WireMockInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final WireMockServer WIRE_MOCK = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        WIRE_MOCK.start();
    }

    public static WireMockServer server() {
        return WIRE_MOCK;
    }

    public static String storeUrl(String name) {
        return String.format("%s/stores/%s", WIRE_MOCK.baseUrl(), name);
    }

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        context.getBeanFactory().registerSingleton("wireMockServer", WIRE_MOCK);
    }
}
