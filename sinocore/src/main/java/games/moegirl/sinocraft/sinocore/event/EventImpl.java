package games.moegirl.sinocraft.sinocore.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class EventImpl<ARGS, HANDLER extends IEventHandler<ARGS>> implements IEvent<ARGS, HANDLER> {

    private volatile List<HANDLER> listeners = Collections.unmodifiableList(Collections.emptyList());

    @Override
    public ARGS invoke(ARGS eventArgs) {
        for (var listener : listeners) {
            listener.accept(eventArgs);
        }
        return eventArgs;
    }

    @Override
    public synchronized void register(HANDLER listener) {
        var updated = new ArrayList<>(listeners);
        updated.add(Objects.requireNonNull(listener));
        updated.sort(null);
        listeners = Collections.unmodifiableList(updated);
    }

    @Override
    public synchronized void unregister(HANDLER listener) {
        var updated = new ArrayList<>(listeners);
        if (updated.remove(listener)) {
            listeners = Collections.unmodifiableList(updated);
        }
    }

    @Override
    public boolean isRegistered(HANDLER listener) {
        return listeners.contains(listener);
    }

    @Override
    public List<HANDLER> getListeners() {
        return listeners;
    }

    @Override
    public synchronized void clearListeners() {
        listeners = Collections.unmodifiableList(Collections.emptyList());
    }
}
