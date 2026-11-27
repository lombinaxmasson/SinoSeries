package games.moegirl.sinocraft.sinocore.event.game;

import games.moegirl.sinocraft.sinocore.event.EventFactory;
import games.moegirl.sinocraft.sinocore.event.ICancellableEventHandler;
import games.moegirl.sinocraft.sinocore.event.IEvent;
import games.moegirl.sinocraft.sinocore.event.game.args.crafting.CartographyTableCraftArgs;

public class CraftingEvents {
    /**
     * Runs when the cartography table computes its result on either logical side.
     * Handlers should compute the same output on both sides and leave gameplay side effects to the server.
     */
    public static final IEvent<CartographyTableCraftArgs, ICancellableEventHandler<CartographyTableCraftArgs>> CARTOGRAPHY_CRAFT = EventFactory.createCancellableEvent(CartographyTableCraftArgs.class);

}
