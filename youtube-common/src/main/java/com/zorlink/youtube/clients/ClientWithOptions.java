package com.zorlink.youtube.clients;

import com.zorlink.youtube.clients.skeleton.Client;

@FunctionalInterface
public interface ClientWithOptions<T extends Client> {
    T create(ClientOptions options);
}
