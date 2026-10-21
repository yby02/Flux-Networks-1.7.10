package sonar.fluxnetworks.common.event;

import cpw.mods.fml.common.eventhandler.Event;
import sonar.fluxnetworks.api.network.IFluxNetwork;
import sonar.fluxnetworks.api.tiles.IFluxConnector;

/**
 * Posted on MinecraftForge.EVENT_BUS.
 * The public no-arg constructors are required by the 1.7.10 event bus, which instantiates
 * every event class once when a listener for it is registered.
 */
public class FluxConnectionEvent extends Event {

    public final IFluxConnector flux;

    public FluxConnectionEvent() {
        this(null);
    }

    public FluxConnectionEvent(IFluxConnector flux) {
        super();
        this.flux = flux;
    }

    public static class Connected extends FluxConnectionEvent {

        public final IFluxNetwork network;

        public Connected() {
            this(null, null);
        }

        public Connected(IFluxConnector flux, IFluxNetwork network) {
            super(flux);
            this.network = network;
        }
    }

    public static class Disconnected extends FluxConnectionEvent {

        public final IFluxNetwork network;

        public Disconnected() {
            this(null, null);
        }

        public Disconnected(IFluxConnector flux, IFluxNetwork network) {
            super(flux);
            this.network = network;
        }
    }
}
