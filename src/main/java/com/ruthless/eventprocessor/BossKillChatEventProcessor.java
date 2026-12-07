package com.ruthless.eventprocessor;

import com.ruthless.utils.RaidUtils;
import com.ruthless.web.RuthlessClient;
import com.ruthless.web.request.BossKillSubmission;
import joptsimple.internal.Strings;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.client.eventbus.Subscribe;

import javax.inject.Inject;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Map.entry;

@Slf4j
public class BossKillChatEventProcessor {

    //These Patterns were grabbed from Runelite's ChatCommandsPlugin.java
    private static final Pattern KILLCOUNT_PATTERN = Pattern.compile("Your (?<pre>completion count for |subdued |completed )?(?:<col=[0-9a-f]{6}>)?(?<boss>.+?)(?:</col>)? (?<post>(?:(?:kill|harvest|lap|completion|success) )?(?:count )?)is: ?<col=[0-9a-f]{6}>(?<kc>[0-9,]+)</col>");
    private static final Pattern KILL_DURATION_PATTERN = Pattern.compile("(?i)(?:(?:Fight |Lap |Challenge |Corrupted challenge )?duration:|Subdued in|(?<!total )completion time:) (?:<col=[0-9a-f]{6}>|@.+?@)(?<time>[0-9:.]+)</col>\\. Personal best: (?:<col=ff0000>|@.+?@)?(?<pb>[0-9:]+(?:\\.[0-9]+)?)");
    private static final Pattern NEW_PB_PATTERN = Pattern.compile("(?i)(?:(?:Fight |Lap |Challenge |Corrupted challenge )?duration:|Subdued in|(?<!total )completion time:) (?:<col=[0-9a-f]{6}>|@.+?@)(?<pb>[0-9:]+(?:\\.[0-9]+)?)</col> \\(new personal best\\)");
    private static final String TEAM_SIZES = "(?<teamsize>\\d+(?:\\+|-\\d+)? players?|Solo)";
    private static final Pattern RAIDS_PB_PATTERN = Pattern.compile("<col=ef20ff>Congratulations - your raid is complete!</col><br>Team size: <col=ff0000>" + TEAM_SIZES + "</col> Duration:</col> <col=ff0000>(?<pb>[0-9:]+(?:\\.[0-9]+)?)</col> \\(new personal best\\)</col>");
    private static final Pattern RAIDS_DURATION_PATTERN = Pattern.compile("<col=ef20ff>Congratulations - your raid is complete!</col><br>Team size: <col=ff0000>" + TEAM_SIZES + "</col> Duration:</col> <col=ff0000>(?<time>[0-9:.]+)</col> Personal best: </col><col=ff0000>(?<pb>[0-9:]+(?:\\.[0-9]+)?)</col>");
    private static final Pattern TFA_RAID_DURATION_PATTERN = Pattern.compile("The Fractured Archive: Total completion time: (?:<col=[0-9a-f]{6}>|@.+?@)(?<time>[0-9:.]+)</col>\\. Personal best: (?:<col=[0-9a-f]{6}>|@.+?@)?(?<pb>[0-9:]+(?:\\.[0-9]+)?)");
    private static final Pattern TFA_PB_PATTERN = Pattern.compile("The Fractured Archive: Total completion time: (?:<col=[0-9a-f]{6}>|@.+?@)(?<pb>[0-9:.]+)</col> \\(new personal best\\)");
    private static final long FIVE_SECONDS_MILLIS = 5000L;

    @Setter
    private String lastBoss = null;
    @Setter
    private int lastKc = -1;
    @Setter
    private double lastTiming = -1;
    @Setter
    private Instant lastUpdateKc;
    @Setter
    private Instant lastUpdateTiming;
    @Setter
    private boolean isNewPb = false;
    @Setter
    private double lastPb = -1;
    @Setter
    private boolean isRaid = false;
    @Setter
    private int raidSize = -1;

    private @Inject RuthlessClient ruthlessClient;
    private @Inject Client client;

    @Subscribe
    public void onChatMessage( ChatMessage chatMessage ) {

        switch (chatMessage.getType()) {
            case GAMEMESSAGE:
            case FRIENDSCHATNOTIFICATION:
                break;
            default:
                return;
        }

        String message = chatMessage.getMessage();

        Matcher matcher = KILLCOUNT_PATTERN.matcher(message);
        if (matcher.find())
        {
            log.debug("kc pattern found");
            final String boss = matcher.group("boss");
            final int kc = Integer.parseInt(matcher.group("kc").replace(",",""));
            setLastBoss(boss);
            setLastKc(kc);
            setLastUpdateKc(Instant.now());
        }

        matcher = KILL_DURATION_PATTERN.matcher(message);
        if(matcher.find()) {
            log.debug("kill duration pattern found");
            setNewPb(false);
            setLastTiming(timeStringToSeconds(matcher.group("time")));
            setLastPb(timeStringToSeconds(matcher.group("pb")));
            setLastUpdateTiming(Instant.now());
        }
        matcher = NEW_PB_PATTERN.matcher(message);
        if(matcher.find()) {
            log.debug("new pb pattern found");
            setNewPb(true);
            setLastTiming(timeStringToSeconds(matcher.group("pb")));
            setLastPb(timeStringToSeconds(matcher.group("pb")));
            setLastUpdateTiming(Instant.now());
        }
        matcher = RAIDS_DURATION_PATTERN.matcher(message);
        if(matcher.find()) {
            log.debug("raids duration pattern found");
            String teamSize = sanitizeTeamSize(matcher.group("teamsize"));
            setNewPb(false);
            setLastTiming(timeStringToSeconds(matcher.group("time")));
            setLastPb(timeStringToSeconds(matcher.group("pb")));
            setRaid(true);
            setRaidSize(Integer.parseInt(teamSize));
            setLastUpdateTiming(Instant.now());
        }
        matcher = RAIDS_PB_PATTERN.matcher(message);
        if(matcher.find()) {
            log.debug("raids pb pattern found");
            String teamSize = sanitizeTeamSize(matcher.group("teamsize"));
            setNewPb(true);
            setLastTiming(timeStringToSeconds(matcher.group("pb")));
            setLastPb(timeStringToSeconds(matcher.group("pb")));
            setRaid(true);
            setRaidSize(Integer.parseInt(teamSize));
            setLastUpdateTiming(Instant.now());
        }
        matcher = TFA_RAID_DURATION_PATTERN.matcher(message);
        if(matcher.find()) {
            log.debug("raids duration pattern found");
            int teamsize = RaidUtils.getBossParty(client, "Fractured Archive").size();
            setNewPb(false);
            setLastTiming(timeStringToSeconds(matcher.group("time")));
            setLastPb(timeStringToSeconds(matcher.group("pb")));
            setRaid(true);
            setRaidSize(teamsize);
            setLastUpdateTiming(Instant.now());

        }
        matcher = TFA_PB_PATTERN.matcher(message);
        if(matcher.find()) {
            log.debug("raids pb pattern found");
            int teamsize = RaidUtils.getBossParty(client, "Fractured Archive").size();
            setNewPb(true);
            setLastTiming(timeStringToSeconds(matcher.group("pb")));
            setLastPb(timeStringToSeconds(matcher.group("pb")));
            setRaid(true);
            setRaidSize(teamsize);
            setLastUpdateTiming(Instant.now());
        }
        if (!Strings.isNullOrEmpty(lastBoss) && lastKc > 0 && lastTiming > 0.0 && validateTiming()) {
            log.debug("new time event emit. Boss: {}, kc: {}, time: {}, pb: {}", lastBoss, lastKc, lastTiming, lastPb);
            Player local = client.getLocalPlayer();
            if( local != null ){
                Collection<String> groupMembers = RaidUtils.getBossParty(client, lastBoss);
                BossKillSubmission submission = BossKillSubmission.builder()
                        .sourceName(lastBoss)
                        .killTimeSeconds(lastTiming)
                        .username(local.getName())
                        .killCount(lastKc)
                        .personalBestTimeSeconds(lastPb)
                        .world(client.getWorld())
                        .groupSize(isRaid ? raidSize : groupMembers.size())
                        .metadata(Map.ofEntries(entry("players", groupMembers)))
                        .build();
                log.debug("submitting event {}", submission);
                ruthlessClient.submitBossTimeRequest(submission);
            }
            setLastBoss(null);
            setLastKc(-1);
            setLastTiming(-1);
            setNewPb(false);
            setRaid(false);
            setRaidSize(-1);
        }

    }

    /** Validate that the submission is recent by verifying that they were all set within the last 5 seconds
     *
     * @return true if valid, false otherwise
     */
    private boolean validateTiming() {
        if (lastUpdateKc == null || lastUpdateTiming == null)
            return false;
        Instant now = Instant.now();
        return now.toEpochMilli() - lastUpdateKc.toEpochMilli() < FIVE_SECONDS_MILLIS
                && now.toEpochMilli() - lastUpdateTiming.toEpochMilli() < FIVE_SECONDS_MILLIS;
    }

    static double timeStringToSeconds(String timeString)
    {
        String[] s = timeString.split(":");
        if (s.length == 2) // mm:ss
        {
            return Integer.parseInt(s[0]) * 60 + Double.parseDouble(s[1]);
        }
        else if (s.length == 3) // h:mm:ss
        {
            return Integer.parseInt(s[0]) * 60 * 60 + Integer.parseInt(s[1]) * 60 + Double.parseDouble(s[2]);
        }
        return Double.parseDouble(timeString);
    }

    private String sanitizeTeamSize(String teamsize) {
        return teamsize.replace("players","")
                .replace("Solo", "1")
                .strip();
    }

}
