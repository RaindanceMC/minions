package de.raindancer.modules.minions.service;

import de.raindancer.modules.minions.MinionsSettings;

/** A service acts and asks rules; it is told when the settings change. */
public interface IMinionsService {

    void settings(MinionsSettings settings);
}
