package mr.armp.certification.sessions;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class ProportionalDraw {
    private static final SecureRandom RANDOM = new SecureRandom();

    static List<String> select(List<Pool> pools, int requested) {
        long total = pools.stream().mapToLong(pool -> pool.ids().size()).sum();
        if (requested > total) throw new IllegalArgumentException("Insufficient question stock");
        var shares = pools.stream().map(pool -> {
            long scaled = (long) requested * pool.ids().size();
            return new Share(pool, (int) (scaled / total), scaled % total);
        }).sorted(Comparator.comparingLong(Share::remainder).reversed()
                .thenComparing(share -> share.pool().code())).toList();

        int remaining = requested - shares.stream().mapToInt(Share::floor).sum();
        var selected = new ArrayList<String>(requested);
        for (int index = 0; index < shares.size(); index++) {
            Share share = shares.get(index);
            int quota = share.floor() + (index < remaining ? 1 : 0);
            var ids = new ArrayList<>(share.pool().ids());
            for (int draw = 0; draw < quota; draw++) {
                int chosen = draw + RANDOM.nextInt(ids.size() - draw);
                java.util.Collections.swap(ids, draw, chosen);
                selected.add(ids.get(draw));
            }
        }
        return selected;
    }

    record Pool(String code, List<String> ids) {}
    private record Share(Pool pool, int floor, long remainder) {}
}
