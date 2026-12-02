package com.uniswap.service;

import com.uniswap.model.PlatformSettings;
import com.uniswap.repository.PlatformSettingsRepository;
import org.springframework.stereotype.Service;

@Service
public class PlatformService {
  private final PlatformSettingsRepository settings;

  public PlatformService(PlatformSettingsRepository settings) {
    this.settings = settings;
  }

  public PlatformSettings settings() {
    return settings.findById(1).orElseGet(PlatformSettings::new);
  }
}
