package li.cil.oc.common.asm.template;

import li.cil.oc.api.API;
import li.cil.oc.api.detail.NetworkAPI;
import li.cil.oc.api.network.Component;
import li.cil.oc.api.network.Environment;
import li.cil.oc.api.network.Message;
import li.cil.oc.api.network.Node;
import li.cil.oc.api.network.Visibility;
import li.cil.oc.api.detail.Builder;
import li.cil.oc.util.SideTracker;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.Matchers.any;
import static org.mockito.Matchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class StaticSimpleEnvironmentTest {
    // A component whose chunk unloads is saved after onChunkUnload; that save must keep the
    // component's address instead of minting a new one, and must not leave a node behind.
    @Test
    public void unloadThenSaveKeepsTheAddress() throws Exception {
        TestComponent meter = new TestComponent();
        String address = StaticSimpleEnvironment.node(meter).address();

        StaticSimpleEnvironment.onChunkUnload(meter);
        NBTTagCompound saved = StaticSimpleEnvironment.writeToNBT(meter, new NBTTagCompound());

        assertEquals(address, saved.getCompoundTag("oc:node").getString("address"));
        assertFalse("the save after unloading left a node in the map", nodes().containsKey(meter));

        TestComponent reloaded = new TestComponent();
        StaticSimpleEnvironment.readFromNBT(reloaded, saved);
        assertEquals(address, StaticSimpleEnvironment.node(reloaded).address());
    }

    // The same tile entity coming back without being read again keeps its address too.
    @Test
    public void revivedComponentKeepsTheAddress() {
        TestComponent meter = new TestComponent();
        String address = StaticSimpleEnvironment.node(meter).address();

        StaticSimpleEnvironment.onChunkUnload(meter);

        assertEquals(address, StaticSimpleEnvironment.node(meter).address());
    }

    // A component that is removed for good forgets its address.
    @Test
    public void invalidatedComponentSavesAFreshNode() {
        TestComponent meter = new TestComponent();
        String address = StaticSimpleEnvironment.node(meter).address();

        StaticSimpleEnvironment.onChunkUnload(meter);
        StaticSimpleEnvironment.invalidate(meter);

        assertFalse(address.equals(StaticSimpleEnvironment.node(meter).address()));
    }

    @Before
    public void fakeNetwork() {
        SideTracker.addServerThread();
        NetworkAPI network = mock(NetworkAPI.class);
        Builder.NodeBuilder nodeBuilder = mock(Builder.NodeBuilder.class);
        Builder.ComponentBuilder componentBuilder = mock(Builder.ComponentBuilder.class);
        when(network.newNode(any(Environment.class), any(Visibility.class))).thenReturn(nodeBuilder);
        when(nodeBuilder.withComponent(anyString())).thenReturn(componentBuilder);
        when(componentBuilder.create()).thenAnswer(invocation -> fakeNode());
        API.network = network;
    }

    // A node with a random address that save and load carry, like the real one.
    private static Component fakeNode() {
        AtomicReference<String> address = new AtomicReference<>(UUID.randomUUID().toString());
        Component node = mock(Component.class);
        when(node.address()).thenAnswer(invocation -> address.get());
        doAnswer(invocation -> {
            ((NBTTagCompound) invocation.getArguments()[0]).setString("address", address.get());
            return null;
        }).when(node).save(any(NBTTagCompound.class));
        doAnswer(invocation -> {
            NBTTagCompound nbt = (NBTTagCompound) invocation.getArguments()[0];
            if (nbt.hasKey("address")) address.set(nbt.getString("address"));
            return null;
        }).when(node).load(any(NBTTagCompound.class));
        return node;
    }

    @SuppressWarnings("unchecked")
    private static Map<Environment, Node> nodes() throws Exception {
        Field field = StaticSimpleEnvironment.class.getDeclaredField("nodes");
        field.setAccessible(true);
        return (Map<Environment, Node>) field.get(null);
    }

    private static final class TestComponent implements SimpleComponentImpl {
        @Override
        public String getComponentName() {
            return "rfmeter";
        }

        @Override
        public Node node() {
            return StaticSimpleEnvironment.node(this);
        }

        @Override
        public void onConnect(Node node) {
        }

        @Override
        public void onDisconnect(Node node) {
        }

        @Override
        public void onMessage(Message message) {
        }

        @Override
        public void validate_OpenComputers() {
        }

        @Override
        public void invalidate_OpenComputers() {
        }

        @Override
        public void onChunkUnload_OpenComputers() {
        }

        @Override
        public void readFromNBT_OpenComputers(NBTTagCompound nbt) {
        }

        @Override
        public NBTTagCompound writeToNBT_OpenComputers(NBTTagCompound nbt) {
            return nbt;
        }
    }
}
