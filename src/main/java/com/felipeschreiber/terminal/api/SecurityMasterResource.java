package com.felipeschreiber.terminal.api;

import com.felipeschreiber.terminal.dto.SecurityInstrument;
import com.felipeschreiber.terminal.service.SecurityMaster;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import java.util.List;

@Path("/api/securities")
@Produces(MediaType.APPLICATION_JSON)
public class SecurityMasterResource {
    private final SecurityMaster master;

    public SecurityMasterResource(SecurityMaster master) {
        this.master = master;
    }

    @GET
    public List<SecurityInstrument> search(@QueryParam("q") String query) {
        if (query == null || query.isBlank()) return master.all();
        if (query.length() > 80) throw new BadRequestException("Search query must not exceed 80 characters");
        return master.search(query);
    }

    @GET
    @Path("/{symbol}")
    public SecurityInstrument get(@PathParam("symbol") String symbol) {
        SecurityInstrument instrument = master.resolve(symbol);
        if (instrument == null) throw new NotFoundException("Instrument not found in the local security master");
        return instrument;
    }
}
