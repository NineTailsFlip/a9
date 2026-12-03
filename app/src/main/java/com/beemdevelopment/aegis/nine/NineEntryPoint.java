package com.beemdevelopment.aegis.nine;

import com.beemdevelopment.aegis.Preferences;
import com.beemdevelopment.aegis.vault.VaultManager;

import dagger.hilt.EntryPoint;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

/**
 * How A9's Kotlin screens reach Aegis's singletons. Aegis's Hilt runs as a Java annotation
 * processor, which doesn't see Kotlin classes, so they can't be {@code @AndroidEntryPoint}s; this
 * interface (in Java) is processed, and the screens read it with {@code EntryPointAccessors}.
 */
@EntryPoint
@InstallIn(SingletonComponent.class)
public interface NineEntryPoint {
    VaultManager vaultManager();

    Preferences preferences();
}
