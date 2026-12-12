package com.felipeschreiber.terminal.api;

import com.felipeschreiber.terminal.dto.MarketDtos.ApiError;
import com.felipeschreiber.terminal.provider.ProviderException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.jboss.logging.Logger;

@Provider
public class ProviderExceptionMapper implements ExceptionMapper<ProviderException> {
    private static final Logger LOG = Logger.getLogger(ProviderExceptionMapper.class);

    @Override
    public Response toResponse(ProviderException exception) {
        LOG.warn("Market data request failed", exception);
        return Response.status(Response.Status.BAD_GATEWAY)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ApiError(exception.getMessage()))
                .build();
    }
}
