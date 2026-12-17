package com.sellspark.SellsHRMS.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Binds {@link ConnectMeetProperties} so the meet client can be configured by environment. */
@Configuration
@EnableConfigurationProperties(ConnectMeetProperties.class)
public class ConnectMeetConfig {
}
