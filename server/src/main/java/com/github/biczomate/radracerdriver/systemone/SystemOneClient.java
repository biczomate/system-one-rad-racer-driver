package com.github.biczomate.radracerdriver.systemone;

import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;
import com.github.biczomate.radracerdriver.systemone.response.SystemOneResponse;

import java.io.IOException;

/**
 * Client of the {@code POST /v1/systemone} endpoint.
 */
public interface SystemOneClient extends AutoCloseable {

    /**
     * Sends the request and waits for its answers.
     *
     * @throws IOException if the request can't be sent, the server answers with an error status
     *                     or the response can't be parsed
     */
    SystemOneResponse ask(SystemOneRequest request) throws IOException;

    @Override
    void close() throws IOException;
}
