"""Every word the game shows, in every language it knows. make_data.py puts them where they belong.

What people say appears above the hotbar, in a single line: it has to be short. make_data.py --check measures it.
"""

SONGS = ("requiem", "dirge", "toccata", "nocturne", "vesper", "wedding")


def spread(prefix, texts, into):
    """{"a": {"b": "text"}} under "x" becomes {"x.a.b": "text"}. Lists are numbered from 0."""
    for key, text in texts.items() if isinstance(texts, dict) else enumerate(texts):
        if isinstance(text, (dict, list, tuple)):
            spread(f"{prefix}{key}.", text, into)
        else:
            into[f"{prefix}{key}"] = text
    return into


def language(names, about, said, organist, songs, advancements, books, disc, by):
    """Puts a whole language together. Every one of them has to have the same keys."""
    out = {}
    for kind, all_of_them in names.items():
        spread(f"{kind}.tilldeath.", all_of_them, out)
    for name, text in about.items():
        out[f"item.tilldeath.{name}.about"] = text
    out |= said
    spread("entity.tilldeath.organist.", organist, out)
    for song, (title, fight, home, long_title) in songs.items():
        out[f"song.tilldeath.{song}"] = title
        if fight:
            out[f"song.tilldeath.{song}.fight"] = fight
        if home:
            out[f"song.tilldeath.{song}.home"] = home
        if long_title:
            out[f"item.tilldeath.music_disc_{song}"] = disc
            out[f"item.tilldeath.music_disc_{song}.desc"] = f"{by} - {long_title}"
            out[f"jukebox_song.tilldeath.{song}"] = f"{by} - {long_title}"
    for name, (title, description) in advancements.items():
        out[f"advancements.tilldeath.{name}.title"] = title
        out[f"advancements.tilldeath.{name}.description"] = description
    for book, (title, _, pages) in books.items():
        out[f"book.tilldeath.{book}"] = title
        for i, page in enumerate(pages, 1):
            out[f"book.tilldeath.{book}.{i}"] = page
    return out


# ---- English

BOOKS = {
    # name: (title, author, pages)
    "diary": ("An Organist's Diary", "The Organist", [
        "Year 1\n\nThe Countess heard me play in the village. She said that her church had an organ. She did not mention that it also had a lock.",
        "Year 3\n\nBuried the second husband. She wept beautifully. While I played the Requiem, the scratch on her cheek closed by itself.\n\nI blamed the candles.",
        "Year 40\n\nWhat I play, happens.\n\nRequiem: she mends.\nDirge: nobody can run.\nToccata: she does not tire.\nNocturne: it gets dark, and there are bats in it.",
        "Year 88\n\nI cannot lift my hands while she is listening. But a guest fell against a pipe today, the one that glowed. The song choked, and she went down like a dropped coat.",
        "Year 89\n\nI write it down for whoever comes next:\n\nSTRIKE THE PIPE THAT GLOWS.\n\nA sword will do. An arrow will do. So will a fist, if one is angry enough.",
        "Year 156\n\nThings I would like, if anybody ever asked:\n\n- flowers, black or red\n- candles\n- cake\n- amethyst\n- a book I have not read\n- a record by somebody else",
        "Year 210\n\nShe keeps a ring ready for the twelfth.\n\nIf I were free, and somebody brought me three different presents first, I believe I would not even mind where that ring came from.",
        "Year 211\n\nSteps in the nave. Whoever it is did not wipe their feet.\n\nI like them already.",
    ]),
    "register": ("Marriage Register", "The Parish", [
        "REGISTER\nof marriages held in this church\n\nThe bride: the Countess, every time.\n\nMusic: the same organist, every time.\n\nCake: see number two.",
        "1. Aldric\nFell down the stairs. There were no stairs yet.\n\n2. Bertram\nChoked on the cake.\n\n3. Caspian\nTurned out to be allergic to bats.",
        "4. Dorian\nDrowned in the font.\n\n5. Edmund\nHit by the bell. By both of them.\n\n6. Florian\nPricked his finger on a rose. All of him, in fact.",
        "7. Gideon\nAsked what had happened to number six.\n\n8. Hadrian\nOld age. It came on very quickly.\n\n9. Ignatius\nWalked into a scythe. Several times.",
        "10. Julius\nWas already dead. Nobody had noticed, least of all Julius.\n\n11. Konrad\nRan for it. The island ends sooner than one thinks.",
        "12.\n\n\nThe line is empty.\nThe ink is still wet.",
    ]),
}

EN = language(
    names={
        "block": {
            "mourning_bricks": "Mourning Bricks", "mourning_brick_stairs": "Mourning Brick Stairs", "mourning_brick_slab": "Mourning Brick Slab", "mourning_brick_wall": "Mourning Brick Wall",
            "cracked_mourning_bricks": "Cracked Mourning Bricks", "chiseled_mourning_bricks": "Chiseled Mourning Bricks", "mourning_pillar": "Mourning Pillar", "mourning_tiles": "Mourning Tiles",
            "rose_glass": "Rose Glass", "vesper_glass": "Vesper Glass", "candelabra": "Candelabra", "organ": "Organ", "organ_pipe": "Organ Pipe", "mourning_altar": "Mourning Altar",
        },
        "item": {
            "widows_scythe": "Widow's Scythe", "lace_parasol": "Lace Parasol", "widows_ring": "Widow's Ring", "wedding_band": "Wedding Band", "funeral_invitation": "Funeral Invitation",
            "widow_spawn_egg": "Widow Spawn Egg", "organist_spawn_egg": "Organist Spawn Egg",
        },
        "entity": {"widow": "The Widow", "organist": "The Organist"},
        "structure": {"cathedral": "Cathedral"},
        "subtitles": {"music": "Organ plays", "choke": "Organ pipe chokes", "wake": "Every key is struck at once", "key": "Organ pipe sounds"},
        "tag.item": {"organist_likes": "The Organist Likes These"},
    },
    about={
        "widows_scythe": "Keeps a little of what it takes. Use it to dash away in a cloud of bats.",
        "lace_parasol": "Hold it while you fall. You will still land, but with style.",
        "widows_ring": "Meant for the twelfth husband. The Organist might like it better.",
        "wedding_band": "Carry it, and death has to ask twice. Then it needs some rest.",
        "funeral_invitation": "Read it in the End to be shown the way. Lay it on her altar to begin.",
    },
    said={
        "itemGroup.tilldeath": "Till Death",
        "entity.tilldeath.widow.rises.0": "“Do sit down. The service is about to begin.”",
        "entity.tilldeath.widow.rises.1": "“All of my husbands are late. There is always room for one more.”",
        "entity.tilldeath.widow.rises.2": "“No flowers? At a funeral? How very modern.”",
        "song.tilldeath.playing": "%s: %s",
        "song.tilldeath.choked": "The pipe chokes, the song stops, and the Widow loses her footing!",
        "block.tilldeath.mourning_altar.taken": "She is still here. One funeral at a time.",
        "block.tilldeath.mourning_altar.empty": "The altar is empty. She would come back if she were invited.",
        "block.tilldeath.mourning_altar.silent": "There is no organ close by. Nobody mourns properly without music.",
        "item.tilldeath.funeral_invitation.nowhere": "The address must be in the outer End. Nothing near here fits it.",
        "item.tilldeath.funeral_invitation.here": "This is the place. Do wipe your feet.",
        "item.tilldeath.funeral_invitation.way": "The service is held %s blocks to the %s.",
        "item.tilldeath.wedding_band.holds": "You promised: till death. This does not count.",
    } | {f"item.tilldeath.funeral_invitation.way.{i}": way for i, way in enumerate(("east", "southeast", "south", "southwest", "west", "northwest", "north", "northeast"))},
    organist={
        "free": "“Quiet. I had forgotten what that sounds like. Thank you.”",
        "page": "“Hands off my pages, please. We hardly know each other.”",
        "fighting": "“I cannot stop! The pipe that glows, hit the pipe that glows!”",
        "bound": "“I may not stop. But hit the pipe that glows, and the song chokes.”",
        "taken": ["“I am spoken for. It is what the band on my finger is for.”", "“How kind. But I have already said yes to somebody.”"],
        "talk": [
            "“Two hundred and eleven years of funerals. I did like the flowers.”",
            "“Nobody ever brings the musician anything. Cake, for example.”",
            "“I am fond of what glitters and what wilts. Amethyst. Roses.”",
            "“One present is polite. Two are kind. Three different ones, and I blush.”",
            "“Do not come to me with her ring yet. Bring three different presents.”",
            "“I have read every book in that tower twice. Bring me another one.”",
        ],
        "follows": "“Lead the way. I have seen enough of one church.”",
        "stays": "“I will wait right here. I have had practice.”",
        "present": ["“I found this. It looked at me the way you do.”", "“For you. Do not ask whose coat it was in.”", "“A little something. Somebody has to spoil you.”"],
        "again": "“You have given me one of those. I am fond of you, not forgetful.”",
        "spoiled": ["“For me? You have married me already. You may stop. Do not stop.”", "“I shall put it with the others. We need a longer shelf.”", "“Careful. I could get used to this. I intend to.”"],
        "present_1": "“For me? Not for the deceased? ... Thank you.”",
        "present_2": "“Another one. People will talk. Well, the dead will.”",
        "present_3": "“Three. I know where this is going. You do still have her ring?”",
        "already": "“You have asked me that. I said yes. It was a good day.”",
        "too_soon": "“A ring? We have barely met. Three different presents first.”",
        "yes": "“Yes. Till death. And after that, we shall see about death.”",
        "afterwards": "“I go where you go. Crouch and take my hand if I should stay.”",
        "hurt": "“You are bleeding on my shoes. Eat something. Please.”",
        "rain": "“Rain. My hair will never forgive you. I already have.”",
        "nether": "“It is warm here, and I own nothing that is not black velvet.”",
        "end": "“Home, more or less. It looks better when one may leave it.”",
        "sun": "“So that is the sun. Could somebody turn it down?”",
        "house": [
            "“If there were an organ close by, I would play for you.”",
            "“More candles. There is no such thing as enough candles.”",
            "“I like it here. Nobody is buried underneath. Is there?”",
            "“Cosy. The ceiling could be sixty feet higher, that is all.”",
            "“Bats in the attic would be nice. Small ones.”",
        ],
        "love": [
            "“Till death, we said. I have looked into it. There are ways around that.”",
            "“I used to count the years. Now I lose count, and I like it.”",
            "“You smell of gunpowder and sheep. Never change.”",
            "“I wrote you something in D minor. That is the cheerful one.”",
            "“Keep that band on you. I did not agree to a short marriage.”",
            "“Eleven husbands, and not one ever touched the organ to turn a page for me.”",
            "“Hold my hand. Mind the rings, some of them are sharp.”",
            "“I dreamed of a wedding again. This time nobody screamed.”",
            "“You look dreadful today. I mean that as the highest praise.”",
        ],
        "hit": "“Do that again, and the next requiem is yours.”",
    },
    songs={
        # name: (title, what it does to a fight, what it does at home, what it says on the disc)
        "requiem": ("Requiem", "the Widow mends herself. Strike the glowing pipe!", "you feel strong enough to carry a coffin alone", "Requiem for Eleven"),
        "dirge": ("Dirge", "your legs turn to lead. Strike the glowing pipe!", "nothing knocks you over that easily", "Dirge"),
        "toccata": ("Toccata", "the Widow does not let up. Strike the glowing pipe!", "your hands are faster than usual", "Toccata"),
        "nocturne": ("Nocturne", "the lights go out. Strike the glowing pipe!", "the dark has nothing to hide from you", "Nocturne"),
        "vesper": ("Vesper", None, "whatever hurts, hurts less", "Vesper"),
        "wedding": ("Wedding March", None, None, "Wedding March"),
        "silence": ("Silence", None, None, None),
    },
    advancements={
        "root": ("Till Death", "Enter the End. Far out on its islands, somebody plays the organ"),
        "uninvited": ("Uninvited", "Walk in on a funeral"),
        "choke": ("Everyone's a Critic", "Strike the organ pipe that glows, in the middle of a song"),
        "widow": ("Widowmaker", "Lay the Widow to rest next to her husbands"),
        "courting": ("Not for the Deceased", "Give the Organist a present that she likes"),
        "married": ("I Do", "Win the Organist over with three different presents, then offer her the Widow's Ring"),
        "vow": ("In Sickness and in Death", "Have your Wedding Band talk death out of it"),
    },
    books=BOOKS,
    disc="Music Disc",
    by="The Organist",
)


# ---- Deutsch

DE = language(
    names={
        "block": {
            "mourning_bricks": "Trauerziegel", "mourning_brick_stairs": "Trauerziegeltreppe", "mourning_brick_slab": "Trauerziegelstufe", "mourning_brick_wall": "Trauerziegelmauer",
            "cracked_mourning_bricks": "Rissige Trauerziegel", "chiseled_mourning_bricks": "Gemeißelte Trauerziegel", "mourning_pillar": "Trauersäule", "mourning_tiles": "Trauerfliesen",
            "rose_glass": "Rosenglas", "vesper_glass": "Vesperglas", "candelabra": "Kandelaber", "organ": "Orgel", "organ_pipe": "Orgelpfeife", "mourning_altar": "Traueraltar",
        },
        "item": {
            "widows_scythe": "Sense der Witwe", "lace_parasol": "Spitzenschirm", "widows_ring": "Ring der Witwe", "wedding_band": "Ehering", "funeral_invitation": "Einladung zur Trauerfeier",
            "widow_spawn_egg": "Witwen-Spawn-Ei", "organist_spawn_egg": "Organistinnen-Spawn-Ei",
        },
        "entity": {"widow": "Die Witwe", "organist": "Die Organistin"},
        "structure": {"cathedral": "Kathedrale"},
        "subtitles": {"music": "Orgel spielt", "choke": "Orgelpfeife verstummt", "wake": "Alle Tasten auf einmal", "key": "Orgelpfeife tönt"},
        "tag.item": {"organist_likes": "Das mag die Organistin"},
    },
    about={
        "widows_scythe": "Behält etwas von dem, was sie nimmt. Benutzen, um als Fledermauswolke zu entwischen.",
        "lace_parasol": "Beim Fallen in der Hand halten. Man landet trotzdem, aber mit Stil.",
        "widows_ring": "Für den zwölften Mann gedacht. Der Organistin steht er besser.",
        "wedding_band": "Wer ihn bei sich hat, den muss der Tod zweimal fragen. Danach muss er ruhen.",
        "funeral_invitation": "Im End gelesen zeigt sie den Weg. Auf dem Altar ruft sie die Witwe zurück.",
    },
    said={
        "itemGroup.tilldeath": "Till Death",
        "entity.tilldeath.widow.rises.0": "„Setz dich doch. Die Trauerfeier beginnt gleich.“",
        "entity.tilldeath.widow.rises.1": "„Meine Männer sind alle selig. Ich bin es noch immer nicht.“",
        "entity.tilldeath.widow.rises.2": "„Keine Blumen? Zu einer Beerdigung? Wie modern.“",
        "song.tilldeath.playing": "%s: %s",
        "song.tilldeath.choked": "Die Pfeife verstummt, und der Witwe wird der Boden unter den Füßen weggezogen!",
        "block.tilldeath.mourning_altar.taken": "Sie ist noch da. Eine Beerdigung nach der anderen.",
        "block.tilldeath.mourning_altar.empty": "Der Altar ist leer. Mit einer Einladung käme sie wohl zurück.",
        "block.tilldeath.mourning_altar.silent": "Weit und breit keine Orgel. Ohne Musik trauert niemand anständig.",
        "item.tilldeath.funeral_invitation.nowhere": "Die Adresse muss im äußeren End liegen. Hier passt nichts dazu.",
        "item.tilldeath.funeral_invitation.here": "Hier ist es. Bitte die Schuhe abtreten.",
        "item.tilldeath.funeral_invitation.way": "Die Trauerfeier findet %s Blöcke weiter im %s statt.",
        "item.tilldeath.wedding_band.holds": "Bis dass der Tod euch scheidet, hieß es. Das hier zählt nicht.",
    } | {f"item.tilldeath.funeral_invitation.way.{i}": way for i, way in enumerate(("Osten", "Südosten", "Süden", "Südwesten", "Westen", "Nordwesten", "Norden", "Nordosten"))},
    organist={
        "free": "„Stille. Ich hatte vergessen, wie die klingt. Danke.“",
        "page": "„Finger weg von meinen Noten, bitte. Wir kennen uns kaum.“",
        "fighting": "„Ich kann nicht aufhören! Die Pfeife, die leuchtet, schlag drauf!“",
        "bound": "„Ich darf nicht aufhören. Aber ein Schlag auf die leuchtende Pfeife hilft.“",
        "taken": ["„Ich bin vergeben. Dafür ist der Ring an meinem Finger da.“", "„Wie lieb. Aber ich habe schon zu jemandem Ja gesagt.“"],
        "talk": [
            "„Zweihundertelf Jahre Beerdigungen. Die Blumen mochte ich.“",
            "„Den Musikern bringt nie jemand etwas mit. Kuchen zum Beispiel.“",
            "„Ich mag, was glitzert, und was welkt. Amethyst. Rosen.“",
            "„Ein Geschenk ist höflich, zwei sind nett. Bei drei verschiedenen werde ich rot.“",
            "„Komm mir noch nicht mit ihrem Ring. Erst drei verschiedene Geschenke.“",
            "„Ich habe jedes Buch im Turm zweimal gelesen. Bring mir ein neues.“",
        ],
        "follows": "„Geh voran. Ich habe genug von immer derselben Kirche.“",
        "stays": "„Ich warte genau hier. Darin habe ich Übung.“",
        "present": ["„Das habe ich gefunden. Es hat mich angesehen wie du.“", "„Für dich. Frag nicht, in wessen Mantel es war.“", "„Eine Kleinigkeit. Irgendwer muss dich ja verwöhnen.“"],
        "again": "„So eins habe ich schon von dir. Ich mag dich, aber ich bin nicht vergesslich.“",
        "spoiled": ["„Für mich? Wir sind doch längst verheiratet. Hör bloß nicht auf.“", "„Das kommt zu den anderen. Wir brauchen ein längeres Regal.“", "„Vorsicht. Daran könnte ich mich gewöhnen. Ich habe es vor.“"],
        "present_1": "„Für mich? Nicht für den Verstorbenen? ... Danke.“",
        "present_2": "„Noch eins. Die Leute werden reden. Na ja, die Toten.“",
        "present_3": "„Drei. Ich ahne, worauf das hinausläuft. Du hast doch noch ihren Ring?“",
        "already": "„Das hast du mich schon gefragt. Ich habe Ja gesagt. Ein guter Tag.“",
        "too_soon": "„Ein Ring? Wir kennen uns kaum. Erst drei verschiedene Geschenke.“",
        "yes": "„Ja. Bis dass der Tod. Und den Tod sehen wir uns dann noch mal an.“",
        "afterwards": "„Ich gehe, wohin du gehst. Ducken und Hand geben, wenn ich warten soll.“",
        "hurt": "„Du blutest mir auf die Schuhe. Iss etwas. Bitte.“",
        "rain": "„Regen. Meine Haare verzeihen dir das nie. Ich schon.“",
        "nether": "„Schön warm hier. Und ich besitze nur schwarzen Samt.“",
        "end": "„Mehr oder weniger daheim. Schöner ist es, wenn man gehen darf.“",
        "sun": "„Das ist also die Sonne. Kann die jemand leiser drehen?“",
        "house": [
            "„Stünde hier irgendwo eine Orgel, würde ich für dich spielen.“",
            "„Mehr Kerzen. Genug Kerzen gibt es überhaupt nicht.“",
            "„Mir gefällt es hier. Darunter liegt niemand begraben. Oder?“",
            "„Gemütlich. Nur die Decke könnte zwanzig Meter höher sein.“",
            "„Fledermäuse auf dem Dachboden wären schön. Kleine.“",
        ],
        "love": [
            "„Bis dass der Tod uns scheidet. Ich habe nachgelesen. Das lässt sich umgehen.“",
            "„Früher habe ich die Jahre gezählt. Jetzt verzähle ich mich, und das ist schön.“",
            "„Du riechst nach Schwarzpulver und Schaf. Bleib so.“",
            "„Ich habe dir etwas in d-Moll geschrieben. Das ist das fröhliche.“",
            "„Behalt den Ring bei dir. Von einer kurzen Ehe war nie die Rede.“",
            "„Elf Männer, und keiner hat an der Orgel je für mich umgeblättert.“",
            "„Gib mir die Hand. Vorsicht mit den Ringen, manche sind scharf.“",
            "„Ich habe wieder von einer Hochzeit geträumt. Diesmal hat niemand geschrien.“",
            "„Du siehst heute furchtbar aus. Das ist das größte Lob, das ich kenne.“",
        ],
        "hit": "„Mach das noch mal, und das nächste Requiem ist deins.“",
    },
    songs={
        "requiem": ("Requiem", "Die Witwe heilt. Schlag auf die leuchtende Pfeife!", "Einen Sarg könntest du jetzt allein tragen", "Requiem für elf"),
        "dirge": ("Klagelied", "Deine Beine werden schwer. Schlag auf die leuchtende Pfeife!", "So leicht wirft dich nichts mehr um", "Klagelied"),
        "toccata": ("Toccata", "Die Witwe gibt keine Ruhe. Schlag auf die leuchtende Pfeife!", "Deine Hände sind schneller als sonst", "Toccata"),
        "nocturne": ("Nocturne", "Die Lichter gehen aus. Schlag auf die leuchtende Pfeife!", "Das Dunkel hat nichts mehr vor dir zu verbergen", "Nocturne"),
        "vesper": ("Vesper", None, "Was wehtut, tut weniger weh", "Vesper"),
        "wedding": ("Hochzeitsmarsch", None, None, "Hochzeitsmarsch"),
        "silence": ("Stille", None, None, None),
    },
    advancements={
        "root": ("Till Death", "Betritt das End. Weit draußen auf seinen Inseln spielt jemand Orgel"),
        "uninvited": ("Ungebeten", "Platze in eine Beerdigung"),
        "choke": ("Jeder ist ein Kritiker", "Schlage mitten im Stück auf die Orgelpfeife, die leuchtet"),
        "widow": ("Zur ewigen Ruhe", "Bette die Witwe neben ihre Männer"),
        "courting": ("Nicht für den Verstorbenen", "Schenke der Organistin etwas, das sie mag"),
        "married": ("Ja, ich will", "Gewinne die Organistin mit drei verschiedenen Geschenken und biete ihr dann den Ring der Witwe an"),
        "vow": ("In schlechten wie in toten Tagen", "Lass deinen Ehering dem Tod die Sache ausreden"),
    },
    books={
        "diary": ("Tagebuch einer Organistin", "", [
            "Jahr 1\n\nDie Gräfin hat mich im Dorf spielen gehört. Ihre Kirche habe eine Orgel, sagte sie. Von dem Schloss an der Tür sagte sie nichts.",
            "Jahr 3\n\nDen zweiten Mann begraben. Sie weinte wunderschön. Während ich das Requiem spielte, schloss sich der Kratzer auf ihrer Wange.\n\nEs lag wohl an den Kerzen.",
            "Jahr 40\n\nWas ich spiele, geschieht.\n\nRequiem: Sie heilt.\nKlagelied: Niemand kann rennen.\nToccata: Sie wird nicht müde.\nNocturne: Es wird dunkel, mit Fledermäusen darin.",
            "Jahr 88\n\nSolange sie zuhört, kann ich die Hände nicht heben. Aber heute fiel ein Gast gegen die Pfeife, die leuchtete. Das Lied brach ab, und sie sank um wie ein leerer Mantel.",
            "Jahr 89\n\nIch schreibe es für den Nächsten auf:\n\nSCHLAG AUF DIE PFEIFE, DIE LEUCHTET.\n\nEin Schwert genügt. Ein Pfeil genügt. Eine Faust auch, wenn sie wütend genug ist.",
            "Jahr 156\n\nWas ich gern hätte, falls je einer fragt:\n\n- Blumen, schwarz oder rot\n- Kerzen\n- Kuchen\n- Amethyst\n- ein neues Buch\n- eine Schallplatte von jemand anderem",
            "Jahr 210\n\nFür den Zwölften liegt schon ein Ring bereit.\n\nWäre ich frei, und jemand brächte mir erst drei verschiedene Geschenke, dann wäre mir ganz gleich, woher dieser Ring kommt.",
            "Jahr 211\n\nSchritte im Kirchenschiff. Die Schuhe hat da niemand abgetreten.\n\nIch mag diesen Gast jetzt schon.",
        ]),
        "register": ("Eheregister", "", [
            "REGISTER\nder Ehen, die in dieser Kirche geschlossen wurden\n\nBraut: immer die Gräfin.\n\nMusik: immer dieselbe Organistin.\n\nKuchen: siehe Nummer zwei.",
            "1. Aldric\nDie Treppe hinuntergefallen. Es gab noch keine Treppe.\n\n2. Bertram\nAm Kuchen erstickt.\n\n3. Caspian\nVertrug keine Fledermäuse.",
            "4. Dorian\nIm Taufbecken ertrunken.\n\n5. Edmund\nVon der Glocke getroffen. Von beiden.\n\n6. Florian\nHat sich an einer Rose gestochen. Überall.",
            "7. Gideon\nHat gefragt, was mit Nummer sechs war.\n\n8. Hadrian\nAltersschwäche. Sie kam sehr plötzlich.\n\n9. Ignatius\nIn eine Sense gelaufen. Mehrmals.",
            "10. Julius\nWar schon tot. Das war niemandem aufgefallen, ihm am wenigsten.\n\n11. Konrad\nIst davongelaufen. Die Insel endet früher, als man denkt.",
            "12.\n\n\nDie Zeile ist leer.\nDie Tinte ist noch feucht.",
        ]),
    },
    disc="Schallplatte",
    by="Die Organistin",
)


# ---- Nederlands

NL = language(
    names={
        "block": {
            "mourning_bricks": "Rouwstenen", "mourning_brick_stairs": "Rouwstenen trap", "mourning_brick_slab": "Rouwstenen plaat", "mourning_brick_wall": "Rouwstenen muur",
            "cracked_mourning_bricks": "Gebarsten rouwstenen", "chiseled_mourning_bricks": "Gebeitelde rouwstenen", "mourning_pillar": "Rouwpilaar", "mourning_tiles": "Rouwtegels",
            "rose_glass": "Rozenglas", "vesper_glass": "Vesperglas", "candelabra": "Kandelaar", "organ": "Orgel", "organ_pipe": "Orgelpijp", "mourning_altar": "Rouwaltaar",
        },
        "item": {
            "widows_scythe": "Zeis van de Weduwe", "lace_parasol": "Kanten parasol", "widows_ring": "Ring van de Weduwe", "wedding_band": "Trouwring", "funeral_invitation": "Rouwkaart",
            "widow_spawn_egg": "Spawn-ei van de Weduwe", "organist_spawn_egg": "Spawn-ei van de Organiste",
        },
        "entity": {"widow": "De Weduwe", "organist": "De Organiste"},
        "structure": {"cathedral": "Kathedraal"},
        "subtitles": {"music": "Orgel speelt", "choke": "Orgelpijp stokt", "wake": "Alle toetsen tegelijk", "key": "Orgelpijp klinkt"},
        "tag.item": {"organist_likes": "Hier houdt de Organiste van"},
    },
    about={
        "widows_scythe": "Elke snee levert je wat leven op. Gebruik hem om als vleermuizen weg te schieten.",
        "lace_parasol": "Houd hem vast terwijl je valt. Je landt nog steeds, maar met stijl.",
        "widows_ring": "Bedoeld voor de twaalfde man. De Organiste staat hij beter.",
        "wedding_band": "Draag hem bij je, en de dood moet het twee keer vragen. Daarna rust hij uit.",
        "funeral_invitation": "Lees hem in de End en hij wijst de weg. Leg hem op haar altaar en ze komt terug.",
    },
    said={
        "itemGroup.tilldeath": "Till Death",
        "entity.tilldeath.widow.rises.0": "“Ga toch zitten. De dienst begint zo.”",
        "entity.tilldeath.widow.rises.1": "“Wijlen mijn mannen waren ook altijd te laat. Er kan er nog één bij.”",
        "entity.tilldeath.widow.rises.2": "“Geen bloemen? Op een begrafenis? Wat modern.”",
        "song.tilldeath.playing": "%s: %s",
        "song.tilldeath.choked": "De pijp stokt, het lied valt stil, en de Weduwe verliest haar evenwicht!",
        "block.tilldeath.mourning_altar.taken": "Ze is er nog. Eén begrafenis tegelijk.",
        "block.tilldeath.mourning_altar.empty": "Het altaar is leeg. Met een rouwkaart zou ze wel terugkomen.",
        "block.tilldeath.mourning_altar.silent": "Nergens een orgel te bekennen. Zonder muziek rouwt niemand fatsoenlijk.",
        "item.tilldeath.funeral_invitation.nowhere": "Het adres moet ergens in de buitenste End zijn. Hier past niets erbij.",
        "item.tilldeath.funeral_invitation.here": "Hier is het. Voeten vegen, graag.",
        "item.tilldeath.funeral_invitation.way": "De dienst is %s blokken naar het %s.",
        "item.tilldeath.wedding_band.holds": "Tot de dood ons scheidt, was de afspraak. Dit telt niet.",
    } | {f"item.tilldeath.funeral_invitation.way.{i}": way for i, way in enumerate(("oosten", "zuidoosten", "zuiden", "zuidwesten", "westen", "noordwesten", "noorden", "noordoosten"))},
    organist={
        "free": "“Stilte. Ik was vergeten hoe dat klinkt. Dank je.”",
        "page": "“Handen van mijn bladmuziek, graag. We kennen elkaar amper.”",
        "fighting": "“Ik kan niet stoppen! De pijp die gloeit, sla op de pijp die gloeit!”",
        "bound": "“Ik mag niet stoppen. Maar sla op de pijp die gloeit, en het lied stokt.”",
        "taken": ["“Ik ben bezet. Daar is die ring aan mijn vinger voor.”", "“Wat lief. Maar ik heb al ja gezegd tegen iemand.”"],
        "talk": [
            "“Tweehonderdelf jaar begrafenissen. De bloemen vond ik mooi.”",
            "“Voor de muzikant neemt nooit iemand iets mee. Taart, bijvoorbeeld.”",
            "“Ik houd van wat glinstert en van wat verwelkt. Amethist. Rozen.”",
            "“Eén cadeau is beleefd, twee is aardig. Bij drie verschillende word ik rood.”",
            "“Kom nog niet aan met haar ring. Eerst drie verschillende cadeaus.”",
            "“Ik heb elk boek in die toren twee keer gelezen. Breng me een ander.”",
        ],
        "follows": "“Ga maar voor. Ik heb genoeg van steeds dezelfde kerk.”",
        "stays": "“Ik wacht precies hier. Daar heb ik ervaring mee.”",
        "present": ["“Dit heb ik gevonden. Het keek naar me zoals jij.”", "“Voor jou. Vraag niet in wiens jas het zat.”", "“Een kleinigheidje. Iemand moet je toch verwennen.”"],
        "again": "“Zo één heb ik al van je. Ik ben dol op je, niet vergeetachtig.”",
        "spoiled": ["“Voor mij? We zijn al getrouwd. Je mag stoppen. Niet stoppen.”", "“Die komt bij de andere. We hebben een langere plank nodig.”", "“Pas op. Hier zou ik aan kunnen wennen. Dat ben ik ook van plan.”"],
        "present_1": "“Voor mij? Niet voor de overledene? ... Dank je.”",
        "present_2": "“Nog één. De mensen gaan praten. Nou ja, de doden.”",
        "present_3": "“Drie. Ik weet waar dit heen gaat. Je hebt haar ring toch nog wel?”",
        "already": "“Dat heb je me al gevraagd. Ik zei ja. Het was een mooie dag.”",
        "too_soon": "“Een ring? We kennen elkaar net. Eerst drie verschillende cadeaus.”",
        "yes": "“Ja. Tot de dood. En over de dood hebben we het dan nog wel.”",
        "afterwards": "“Ik ga waar jij gaat. Buk en pak mijn hand als ik moet blijven.”",
        "hurt": "“Je bloedt op mijn schoenen. Eet iets. Alsjeblieft.”",
        "rain": "“Regen. Mijn haar vergeeft het je nooit. Ik allang.”",
        "nether": "“Warm hier. En ik bezit alleen maar zwart fluweel.”",
        "end": "“Min of meer thuis. Het is mooier als je er weg mag.”",
        "sun": "“Dus dat is de zon. Kan iemand die wat zachter zetten?”",
        "house": [
            "“Als hier ergens een orgel stond, zou ik voor je spelen.”",
            "“Meer kaarsen. Genoeg kaarsen bestaat niet.”",
            "“Ik vind het fijn hier. Er ligt niemand onder begraven. Toch?”",
            "“Knus. Alleen het plafond mag twintig meter hoger.”",
            "“Vleermuizen op zolder zou gezellig zijn. Kleintjes.”",
        ],
        "love": [
            "“Tot de dood, zeiden we. Ik heb het nagekeken. Daar is omheen te werken.”",
            "“Vroeger telde ik de jaren. Nu raak ik de tel kwijt, en dat bevalt me.”",
            "“Je ruikt naar buskruit en schaap. Nooit veranderen.”",
            "“Ik heb iets voor je geschreven in d-klein. Dat is het vrolijke.”",
            "“Houd die ring bij je. Van een kort huwelijk was geen sprake.”",
            "“Elf mannen, en niet één sloeg er ooit aan het orgel een blad voor me om.”",
            "“Geef me je hand. Pas op voor de ringen, sommige zijn scherp.”",
            "“Ik droomde weer van een bruiloft. Deze keer gilde er niemand.”",
            "“Je ziet er vreselijk uit vandaag. Dat is het mooiste wat ik kan zeggen.”",
        ],
        "hit": "“Doe dat nog eens, en het volgende requiem is voor jou.”",
    },
    songs={
        "requiem": ("Requiem", "de Weduwe geneest. Sla op de gloeiende pijp!", "je zou nu in je eentje een kist kunnen dragen", "Requiem voor elf"),
        "dirge": ("Klaagzang", "je benen worden van lood. Sla op de gloeiende pijp!", "zo makkelijk ga je niet meer om", "Klaagzang"),
        "toccata": ("Toccata", "de Weduwe weet van geen ophouden. Sla op de gloeiende pijp!", "je handen zijn sneller dan anders", "Toccata"),
        "nocturne": ("Nocturne", "de lichten gaan uit. Sla op de gloeiende pijp!", "het donker heeft niets meer voor je te verbergen", "Nocturne"),
        "vesper": ("Vesper", None, "wat pijn doet, doet minder pijn", "Vesper"),
        "wedding": ("Bruidsmars", None, None, "Bruidsmars"),
        "silence": ("Stilte", None, None, None),
    },
    advancements={
        "root": ("Till Death", "Betreed de End. Ver weg op de eilanden speelt iemand orgel"),
        "uninvited": ("Onuitgenodigd", "Loop binnen bij een begrafenis"),
        "choke": ("Iedereen is criticus", "Sla midden in een stuk op de orgelpijp die gloeit"),
        "widow": ("Rust in vrede", "Leg de Weduwe te rusten naast haar mannen"),
        "courting": ("Niet voor de overledene", "Geef de Organiste een cadeau waar ze van houdt"),
        "married": ("Ja, ik wil", "Win de Organiste met drie verschillende cadeaus en bied haar dan de Ring van de Weduwe aan"),
        "vow": ("In goede en in dode dagen", "Laat je trouwring de dood op andere gedachten brengen"),
    },
    books={
        "diary": ("Dagboek van een organiste", "", [
            "Jaar 1\n\nDe gravin hoorde me spelen in het dorp. Ze zei dat haar kerk een orgel had. Over het slot op de deur zei ze niets.",
            "Jaar 3\n\nDe tweede man begraven. Ze huilde prachtig. Terwijl ik het Requiem speelde, ging de kras op haar wang vanzelf dicht.\n\nHet zal aan de kaarsen liggen.",
            "Jaar 40\n\nWat ik speel, gebeurt.\n\nRequiem: ze geneest.\nKlaagzang: niemand kan rennen.\nToccata: ze wordt niet moe.\nNocturne: het wordt donker, met vleermuizen erin.",
            "Jaar 88\n\nZolang ze luistert, krijg ik mijn handen niet van de toetsen. Maar vandaag viel een gast tegen de pijp die gloeide. Het lied stokte, en zij zakte in als een lege jas.",
            "Jaar 89\n\nIk schrijf het op voor wie na mij komt:\n\nSLA OP DE PIJP DIE GLOEIT.\n\nEen zwaard is goed. Een pijl is goed. Een vuist ook, als hij boos genoeg is.",
            "Jaar 156\n\nWat ik graag zou hebben, mocht iemand het ooit vragen:\n\n- bloemen, zwart of rood\n- kaarsen\n- taart\n- amethist\n- een nieuw boek\n- een plaat van iemand anders",
            "Jaar 210\n\nVoor de twaalfde ligt al een ring klaar.\n\nAls ik vrij was, en iemand bracht me eerst drie verschillende cadeaus, dan maakte het me niet eens uit waar die ring vandaan kwam.",
            "Jaar 211\n\nVoetstappen in de kerk. De voeten zijn niet geveegd.\n\nIk mag deze gast nu al.",
        ]),
        "register": ("Huwelijksregister", "", [
            "REGISTER\nvan huwelijken, gesloten in deze kerk\n\nDe bruid: elke keer de gravin.\n\nMuziek: elke keer dezelfde organiste.\n\nTaart: zie nummer twee.",
            "1. Aldric\nVan de trap gevallen. Er was nog geen trap.\n\n2. Bertram\nGestikt in de taart.\n\n3. Caspian\nBleek niet tegen vleermuizen te kunnen.",
            "4. Dorian\nVerdronken in het doopvont.\n\n5. Edmund\nGeraakt door de klok. Door allebei.\n\n6. Florian\nPrikte zich aan een roos. Overal.",
            "7. Gideon\nVroeg wat er met nummer zes was.\n\n8. Hadrian\nOuderdom. Die kwam heel plotseling.\n\n9. Ignatius\nIn een zeis gelopen. Meermaals.",
            "10. Julius\nWas al dood. Dat was niemand opgevallen, hem nog het minst.\n\n11. Konrad\nZette het op een lopen. Het eiland houdt eerder op dan je denkt.",
            "12.\n\n\nDe regel is leeg.\nDe inkt is nog nat.",
        ]),
    },
    disc="Muziekplaat",
    by="De Organiste",
)

LANGUAGES = {"en_us": EN, "de_de": DE, "nl_nl": NL}
