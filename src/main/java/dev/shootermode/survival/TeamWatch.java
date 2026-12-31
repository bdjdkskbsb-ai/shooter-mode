package dev.shootermode.survival;

import java.util.*;
import java.util.function.Predicate;

/** Per-world-session roster. Only a committed batch can grant membership. */
final class TeamWatch {
    private final Map<UUID,List<UUID>> groups=new HashMap<>();
    private final Set<UUID> active=new HashSet<>();

    void start(List<UUID> party) {
        List<UUID> roster=List.copyOf(party);
        if(roster.size()<2 || roster.size()>4 || new HashSet<>(roster).size()!=roster.size())
            throw new IllegalArgumentException();
        for(UUID id:roster)groups.put(id,roster);
        active.addAll(roster);
    }

    void returned(UUID id){active.remove(id);}
    void remove(UUID id){returned(id);groups.remove(id);}
    boolean empty(){return groups.isEmpty();}

    UUID select(UUID viewer,UUID previous,boolean next,Predicate<UUID> eligible) {
        List<UUID> team=groups.get(viewer);
        if(team==null || active.contains(viewer))return null;
        List<UUID> options=team.stream().filter(id->!id.equals(viewer) && groups.get(id)==team
            && active.contains(id) && eligible.test(id)).toList();
        if(options.isEmpty())return null;
        int index=previous==null?-1:options.indexOf(previous);
        return options.get(index<0?0:(index+(next?1:0))%options.size());
    }
}
