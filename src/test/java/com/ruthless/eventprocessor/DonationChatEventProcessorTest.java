package com.ruthless.eventprocessor;

import com.google.inject.Guice;
import com.google.inject.testing.fieldbinder.Bind;
import com.google.inject.testing.fieldbinder.BoundFieldModule;
import com.ruthless.RuthlessConfig;
import com.ruthless.RuthlessPlugin;
import com.ruthless.ui.overlay.EventCodewordOverlay;
import com.ruthless.web.RuthlessClient;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.infobox.InfoBoxManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import static org.mockito.Mockito.when;

public class DonationChatEventProcessorTest {

    @Bind
    @InjectMocks
    DonationChatEventProcessor processor;

    @Bind
    protected Client client = Mockito.mock(Client.class);

    @Bind
    protected RuthlessClient rc = Mockito.mock(RuthlessClient.class);

    @Bind
    protected RuthlessConfig config = Mockito.mock(RuthlessConfig.class);

    @Bind
    protected RuthlessPlugin plugin = Mockito.spy(RuthlessPlugin.class);

    @Bind
    protected ClanMemberProcessor cmp = Mockito.mock(ClanMemberProcessor.class);

    @Bind
    protected InfoBoxManager infoBoxManager = Mockito.mock(InfoBoxManager.class);

    @Bind
    protected OverlayManager overlayManager = Mockito.mock(OverlayManager.class);

    @Bind
    protected LootReceivedProcessor lootReceivedProcessor = Mockito.mock(LootReceivedProcessor.class);

    @Bind
    protected ConfigManager configManager = Mockito.mock(ConfigManager.class);

    @Bind
    protected ItemManager itemManager = Mockito.mock(ItemManager.class);

    @Bind
    protected ChatMessageManager chatMessageManager = Mockito.mock(ChatMessageManager.class);

    @Bind
    protected EventCodewordOverlay eventCodewordOverlay = Mockito.mock(EventCodewordOverlay.class);

    @Bind
    protected Player localPlayer = Mockito.mock(Player.class);

    private AutoCloseable mocks;

    @BeforeEach
    protected void setUp() {
        this.mocks = MockitoAnnotations.openMocks(this);
        Guice.createInjector(BoundFieldModule.of(this)).injectMembers(this);
        Player player = Mockito.mock(Player.class);
        when(localPlayer.getName()).thenReturn("RuthlessPvmR");
        when(client.getLocalPlayer()).thenReturn(localPlayer);
        when(client.getWorld()).thenReturn(479);
    }

    @AfterEach
    protected void cleanUp() throws Exception {
        mocks.close();
    }

    @Test
    public void test_donationMessage() {
        String message = "<int_0=100000>RuthlessPvmR has deposited <int_0:spacer> coins into the coffer.";
        ChatMessage msg = new ChatMessage();
        msg.setType(ChatMessageType.CLAN_MESSAGE);
        msg.setMessage(message);

        processor.onChatMessage(msg);

        Mockito.verify(rc).submitDonation(Mockito.any());
    }

}
