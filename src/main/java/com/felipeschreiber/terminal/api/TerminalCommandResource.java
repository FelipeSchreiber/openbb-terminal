package com.felipeschreiber.terminal.api;

import com.felipeschreiber.terminal.dto.SecurityInstrument;
import com.felipeschreiber.terminal.provider.MarketDataProvider;
import com.felipeschreiber.terminal.provider.MarketDataProviderFactory;
import com.felipeschreiber.terminal.service.SecurityMaster;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bloomberg-inspired command dispatcher; commands are parsed, never evaluated. */
@Path("/api/command")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class TerminalCommandResource {
    private static final Pattern COMMAND = Pattern.compile("^([A-Z]{2,5})(?:\\s+([A-Z0-9][A-Z0-9.\\-^=]{0,19}))?$");
    private final MarketDataProvider market;
    private final SecurityMaster securities;

    @Inject
    public TerminalCommandResource(MarketDataProviderFactory factory, SecurityMaster securities) {
        this(factory.getProvider(), securities);
    }

    public TerminalCommandResource(MarketDataProvider market, SecurityMaster securities) {
        this.market = market;
        this.securities = securities;
    }

    public record CommandRequest(String command) {}
    public record CommandResponse(String command, String description, String symbol,
                                  SecurityInstrument security, Object data) {}

    @POST
    public CommandResponse execute(CommandRequest request) {
        if (request == null || request.command() == null || request.command().isBlank()
                || request.command().length() > 100) {
            throw new BadRequestException("Command must contain 1 to 100 characters");
        }
        String command = request.command().trim().toUpperCase(Locale.ROOT);
        if ("HELP".equals(command)) {
            return new CommandResponse(command, "DES <ticker> | GP <ticker> | FA <ticker> | NEWS <ticker> | HELP",
                    null, null, Map.of(
                    "DES", "Description and current quote",
                    "GP", "Price history",
                    "FA", "Fundamental income statement",
                    "NEWS", "Company news",
                    "HELP", "Show supported commands"));
        }
        Matcher matcher = COMMAND.matcher(command);
        if (!matcher.matches() || matcher.group(2) == null) {
            throw new BadRequestException("Use HELP or a command followed by a ticker, e.g. DES PETR4");
        }
        String function = matcher.group(1);
        String symbol = matcher.group(2);
        SecurityInstrument security = securities.resolve(symbol);
        if (security == null) throw new NotFoundException("Ticker is not registered in the local security master: " + symbol);
        Object data;
        String description;
        switch (function) {
            case "DES" -> {
                data = Map.of("quote", market.quote(symbol), "profile", market.profile(symbol));
                description = "Security description and quote";
            }
            case "GP" -> {
                data = market.history(symbol);
                description = "Price history";
            }
            case "FA" -> {
                data = market.income(symbol);
                description = "Fundamental income statement";
            }
            case "NEWS" -> {
                data = market.news(symbol);
                description = "Company news";
            }
            default -> throw new BadRequestException("Unsupported command: " + function + ". Use HELP.");
        }
        return new CommandResponse(command, description, symbol, security, data);
    }
}
