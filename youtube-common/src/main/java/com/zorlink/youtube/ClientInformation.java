package com.zorlink.youtube;

import com.zorlink.youtube.clients.skeleton.Client;
import com.zorlink.youtube.polyfill.DetailMessageBuilder;

public class ClientInformation extends Exception {
    private ClientInformation(String message) {
        super(message, null, false, false);
    }

    public static ClientInformation create(Client client) {
        DetailMessageBuilder builder = new DetailMessageBuilder();
        builder.appendField("client.identifier", client.getIdentifier());
        builder.appendField("client.options", client.getOptions());
        return new ClientInformation(builder.toString());
    }
}
