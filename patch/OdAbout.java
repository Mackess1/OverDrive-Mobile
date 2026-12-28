package com.overdrive.remote.alive;

import com.overdrive.remote.MainActivity;
import com.overdrive.remote.pages.MorePageKt;
import java.util.Arrays;
import java.util.Collections;

/** About, from the More pop-up: app and car updates, and the car's version details. */
final class OdAbout extends CarPage {
    OdAbout(MainActivity host) { super(host, "About"); }

    @Override void load() {
        getBody().removeAllViews();
        Hooks.updatesSection(this);
        part(Tr.ts("Details"), Arrays.asList(
            row(Tr.ts("What's new"), Tr.ts("Every version of the app and what changed"), "ux_list",
                () -> openLink("https://github.com/Mackess1/OverDrive-Mobile/blob/main/CHANGELOG.md")),
            row(Tr.ts("Versions and vehicle info"), null, "ux_info", () -> push(MorePageKt.AboutPage(c)))));
        part(Tr.ts("Thanks to"), Collections.singletonList(row("centavodev", Tr.ts("Made the Portuguese translation and the separate notification switches, and suggested charging costs and the spreadsheet export"), "ux_spark",
                () -> openLink("https://github.com/centavodev"))));
    }
}
