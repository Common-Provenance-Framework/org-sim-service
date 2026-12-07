package org.commonprovenanceframework.orgsim.support;

import org.commonprovenanceframework.orgsim.support.orgsim.OrgSimClient;
import org.commonprovenanceframework.orgsim.support.proxy.GeneratorTraffic;
import org.commonprovenanceframework.orgsim.support.store.StoreStub;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@AutoConfigureRestTestClient
@ContextConfiguration(initializers = {SimulatorInitializer.class, WireMockInitializer.class})
@Import({IntegrationTestData.class, OrgSimClient.class, GeneratorTraffic.class, StoreStub.class})
@ExtendWith(WireMockResetExtension.class)
public @interface IntegrationTest {
}
