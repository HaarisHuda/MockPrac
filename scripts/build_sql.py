"""Build the SQL library and calculate expected results with HSQLDB."""
import json
import atexit
import os
import subprocess
from pathlib import Path
from sql_samples import SAMPLES, build_sample
from sql_edge_cases import edge_cases
from sql_collection import CATALOG, TOPICS, build_extra, two_mark_cases


ROOT = Path(__file__).resolve().parents[1]
_bridge = None


def fixture_request(request):
    global _bridge
    if _bridge is None:
        (ROOT/"build").mkdir(exist_ok=True)
        subprocess.run(["javac", "-encoding", "UTF-8", "-sourcepath", "src", "-d", "build",
                        "scripts/HsqlFixtures.java"], cwd=ROOT, check=True)
        _bridge = subprocess.Popen(["java", "-Dfile.encoding=UTF-8", "-cp", os.pathsep.join(["build","lib/*"]),
                                    "HsqlFixtures"], cwd=ROOT, stdin=subprocess.PIPE,
                                   stdout=subprocess.PIPE, text=True, encoding="utf-8")
        atexit.register(_bridge.wait)
        atexit.register(_bridge.stdin.close)
    _bridge.stdin.write(json.dumps(request) + "\n")
    _bridge.stdin.flush()
    result = json.loads(_bridge.stdout.readline())
    if isinstance(result, dict) and "error" in result:
        raise ValueError(f"{result['error']} in {request.get('sql',request.get('ddl'))}")
    return result


def fixture_database(ddl, tables, rows):
    fixture_request(dict(ddl=ddl, tables=tables, rows=rows))
    return lambda sql: fixture_request(dict(sql=sql))


PAPERS = [
    ("academy", "Training academy", "An academy enrols learners in courses at regional centres. Each course booking bills a number of teaching hours at an hourly rate. Learners can pay in instalments.",
     "Learner Centre Booking Receipt".split(), "CourseCode Hours HourlyRate".split(),
     ["East Academy", "West Academy", "City Academy", "Hill Academy", "Lake Academy"],
     ["1-Java", "2-Data", "3-Web", "Trial"], "Tuition", 300, 150, 400),
    ("marina", "Marina reservations", "A harbour authority leases berths to boat owners across its marinas. Each lease covers a number of days at a daily rate. The authority records deposits against individual leases.",
     "Owner Marina Lease Deposit".split(), "BerthClass Days DailyRate".split(),
     ["Coral Quay", "Beacon Pier", "Lagoon Dock", "Reef Basin", "Shelter Cove"],
     ["1-Inshore", "2-Coastal", "3-Offshore", "Visitor"], "Mooring", 180, 90, 650),
    ("festival", "Festival stalls", "A festival board allocates stalls to traders at multiple fairs. Stall fees depend on floor area and the price per square metre. Collections may arrive in several payments.",
     "Trader Fair Stall Collection".split(), "StallClass AreaSqM RatePerSqM".split(),
     ["Craft Week", "Winter Bazaar", "Food Fair", "River Market", "Spring Show"],
     ["1-Food", "2-Craft", "3-Retail", "Pop-up"], "Exhibitor", 120, 60, 250),
]


def generate(spec):
    key, title, story, tables, fields, places, kinds, label, high, mid, threshold = spec
    person, site, unit, payment = tables
    pid, sid, uid, tid = [name + "Id" for name in tables]
    pname, sname = person + "Name", site + "Name"
    kind, qty, rate = fields
    structure = [
        [(pid,"VARCHAR(255) PRIMARY KEY NOT NULL","Unique registered participant"),(pname,"VARCHAR(255) NOT NULL","Display name, possibly shared"),("JoinYear","INTEGER NOT NULL","Year of registration"),("Proof","VARCHAR(255) NOT NULL","Identity document type"),("Phone","VARCHAR(255) NOT NULL","Contact number stored as text")],
        [(sid,"VARCHAR(255) PRIMARY KEY NOT NULL","Unique venue"),(sname,"VARCHAR(255) NOT NULL","Venue name"),("City","VARCHAR(255) NOT NULL","Venue city"),("Capacity","INTEGER NOT NULL","Published capacity"),("Opened","DATE NOT NULL","Opening date, YYYY-MM-DD")],
        [(sid,"VARCHAR(255) NOT NULL","Parent venue"),(uid,"VARCHAR(255) NOT NULL","Local identifier within the venue"),(kind,"VARCHAR(255) NOT NULL","Category code"),(qty,"INTEGER NOT NULL","Billable quantity"),(rate,"DECIMAL(18,6) NOT NULL","Price per billable unit in INR"),(pid,"VARCHAR(255) NOT NULL","Registered participant")],
        [(tid,"VARCHAR(255) PRIMARY KEY NOT NULL","Unique payment reference"),(sid,"VARCHAR(255) NOT NULL","Venue of the allocation"),(uid,"VARCHAR(255) NOT NULL","Local allocation identifier"),("Amount","DECIMAL(18,6) NOT NULL","Amount received in INR"),("PaidOn","DATE NOT NULL","Date received, YYYY-MM-DD")],
    ]
    constraints = [[], [], [f"PRIMARY KEY ({sid},{uid})",f"FOREIGN KEY ({sid}) REFERENCES {site}({sid})",f"FOREIGN KEY ({pid}) REFERENCES {person}({pid})"],
                   [f"FOREIGN KEY ({sid},{uid}) REFERENCES {unit}({sid},{uid})"]]
    ddl = []
    for table, columns, keys in zip(tables, structure, constraints):
        declarations = [f"{n} {t}" for n,t,_ in columns] + keys
        ddl.append(f"CREATE TABLE {table} ({', '.join(declarations)});")

    questions = []
    def question(title, prompt, sql, ordered=False):
        questions.append(dict(title=title, prompt=prompt, sql=sql, ordered=ordered,
                              marks=2 if len(questions)<4 else 3))
    question("Matching registrations",f"Find distinct {person} records where another ID has both the same name and the same Proof. Display {pid}, {pname} and Proof once per qualifying ID. A shared name alone is insufficient.",
             f"SELECT {pid},{pname},Proof FROM {person} a WHERE EXISTS (SELECT 1 FROM {person} b WHERE b.{pname}=a.{pname} AND b.Proof=a.Proof AND b.{pid}<>a.{pid})")
    question("Capacity bands",f"Display every {site}'s {sid}, {sname}, Capacity and classification as BAND. Label capacity of {high} or more 'Large', {mid} through {high-1} 'Medium', and anything smaller 'Small'.",
             f"SELECT {sid},{sname},Capacity,CASE WHEN Capacity>={high} THEN 'Large' WHEN Capacity>={mid} THEN 'Medium' ELSE 'Small' END AS BAND FROM {site}")
    question("Rate threshold",f"Exclude category '{kinds[-1]}'. Select allocations whose {rate}, rounded upward to the next integer (an integer stays unchanged), is at least {threshold}. Display {sid}, {uid}, the first character of {kind} as GRADE, the constant '{label}' as FEEGROUP, and the original {rate}.",
             f"SELECT {sid},{uid},substr({kind},1,1) AS GRADE,'{label}' AS FEEGROUP,{rate} FROM {unit} WHERE {kind}<>'{kinds[-1]}' AND {rate}>{threshold-1}")
    question("Days to payment",f"For each {payment}, display {tid}, {sid}, {uid} and the whole calendar days from its venue's Opened date to PaidOn as ELAPSED_DAYS. A payment on opening day has elapsed time zero. Sort by {tid} ascending.",
             f"SELECT p.{tid},p.{sid},p.{uid},CAST(datediff('day',v.Opened,p.PaidOn) AS INTEGER) AS ELAPSED_DAYS FROM {payment} p JOIN {site} v USING ({sid}) ORDER BY p.{tid}",True)
    question("Busiest opening year",f"Consider only venues with Capacity at least {mid}. Find the calendar year or years in which the largest number of those venues opened. Display the four-digit year as OPENYEAR and the count as VENUES. Include all ties.",
             f"WITH counts AS (SELECT to_char(Opened,'YYYY') AS OPENYEAR,count(*) AS VENUES FROM {site} WHERE Capacity>={mid} GROUP BY to_char(Opened,'YYYY')) SELECT * FROM counts WHERE VENUES=(SELECT max(VENUES) FROM counts)")
    question("Newest participants",f"Determine the most recent JoinYear across the entire {person} table. Among participants from that year, keep those whose Phone begins with '9'. Display {pid}, {pname}, JoinYear and {sid} for every venue where they hold an allocation. Display each participant–venue combination once. Sort by {pid}, then {sid}, ascending.",
             f"SELECT DISTINCT a.{pid},a.{pname},a.JoinYear,u.{sid} FROM {person} a JOIN {unit} u USING({pid}) WHERE a.JoinYear=(SELECT max(JoinYear) FROM {person}) AND a.Phone LIKE '9%' ORDER BY 1,4",True)
    question("Outstanding balances",f"For each allocation, compute its charge as {qty} × {rate}. Subtract all payments for that allocation, counting an unpaid allocation as zero received. Keep balances that are positive before rounding. Display {pid}, {sid}, {uid} and the balance rounded to two decimal places as DUE. Sort ascending by the first three columns. Local allocation IDs may repeat across venues.",
             f"SELECT u.{pid},u.{sid},u.{uid},round(u.{qty}*u.{rate}-coalesce(sum(p.Amount),0),2) AS DUE FROM {unit} u LEFT JOIN {payment} p USING({sid},{uid}) GROUP BY u.{sid},u.{uid},u.{pid},u.{qty},u.{rate} HAVING u.{qty}*u.{rate}-coalesce(sum(p.Amount),0)>0 ORDER BY 1,2,3",True)
    question("Venue collection register",f"List every venue in Pune, including those without allocations. Display {sid}, allocation ID as ALLOCATION, payment ID as REFERENCE and PaidOn as RECEIVED. Preserve every payment. For unpaid allocations keep the allocation ID and display 'NA' in both payment fields. For a venue without allocations display 'NA' in all three missing fields. Sort by {sid}, ALLOCATION and REFERENCE ascending.",
             f"SELECT v.{sid},coalesce(u.{uid},'NA') AS ALLOCATION,coalesce(p.{tid},'NA') AS REFERENCE,coalesce(to_char(p.PaidOn,'YYYY-MM-DD'),'NA') AS RECEIVED FROM {site} v LEFT JOIN {unit} u USING({sid}) LEFT JOIN {payment} p USING({sid},{uid}) WHERE v.City='Pune' ORDER BY 1,2,3",True)

    # Give the later papers different query decisions within the same marking scheme.
    def replace(number, title, prompt, sql, ordered=False):
        questions[number-1].update(title=title, prompt=prompt, sql=sql, ordered=ordered)

    if key == "marina":
        replace(1, "Conflicting identity proofs",
                "Flag owners who share their name with another owner but supplied different proof types. Display OwnerId, OwnerName and Proof once for each affected owner, even if several other records match.",
                "SELECT OwnerId,OwnerName,Proof FROM Owner a WHERE EXISTS (SELECT 1 FROM Owner b WHERE a.OwnerName=b.OwnerName AND a.Proof<>b.Proof)")
        replace(3, "Daily berth tariff",
                "For non-Visitor leases whose Days are at least 3, display MarinaId, LeaseId, the text after the hyphen in BerthClass as ZONE and the charge for the whole lease rounded to the nearest rupee as TARIFF. Sort by TARIFF descending, then MarinaId and LeaseId ascending.",
                "SELECT MarinaId,LeaseId,substr(BerthClass,instr(BerthClass,'-')+1) AS ZONE,round(Days*DailyRate) AS TARIFF FROM Lease WHERE BerthClass<>'Visitor' AND Days>=3 ORDER BY TARIFF DESC,MarinaId,LeaseId", True)
        replace(5, "Marinas with the most owners",
                "Among marinas with at least one lease, find all marinas serving the largest number of distinct owners. Multiple leases held by one owner at the same marina count once. Display MarinaId and the owner count as OWNERS. Include all ties.",
                "WITH m AS (SELECT MarinaId,count(DISTINCT OwnerId) AS OWNERS FROM Lease GROUP BY MarinaId) SELECT * FROM m WHERE OWNERS=(SELECT max(OWNERS) FROM m)")
        replace(7, "Owner account arrears",
                "Compute each lease's invoice as Days times DailyRate. Add all deposits for that lease using both MarinaId and LeaseId. An unpaid lease has zero deposits. Sum only positive lease balances per owner. Owners cannot offset one lease with excess credit on another. Display OwnerId and the total rounded to two decimal places as ARREARS, highest first, breaking ties by OwnerId ascending.",
                "WITH bills AS (SELECT OwnerId,l.MarinaId,l.LeaseId,Days*DailyRate-coalesce(sum(Amount),0) AS due FROM Lease l LEFT JOIN Deposit d USING(MarinaId,LeaseId) GROUP BY l.MarinaId,l.LeaseId,OwnerId,Days,DailyRate) SELECT OwnerId,round(sum(due),2) AS ARREARS FROM bills WHERE due>0 GROUP BY OwnerId ORDER BY ARREARS DESC,OwnerId", True)
    if key == "festival":
        replace(1, "Shared trader names",
                "List each trader name registered under more than one TraderId, regardless of proof type or registration year. Return TraderName and the number of registrations as REGISTRATIONS. List each shared name once.",
                "SELECT TraderName,count(*) AS REGISTRATIONS FROM Trader GROUP BY TraderName HAVING count(*)>1")
        replace(2, "Stall size bands",
                "For every stall, display FairId, StallId, AreaSqM and a size label as BAND. Up to and including 3 square metres is 'Kiosk', 4 or 5 is 'Standard', and 6 or more is 'Pavilion'.",
                "SELECT FairId,StallId,AreaSqM,CASE WHEN AreaSqM<=3 THEN 'Kiosk' WHEN AreaSqM<=5 THEN 'Standard' ELSE 'Pavilion' END AS BAND FROM Stall")
        replace(4, "First collection delay",
                "For every stall with at least one collection, find the earliest PaidOn date for that stall. Display FairId, StallId, that date as FIRST_PAID, and whole calendar days since the fair's Opened date as WAIT_DAYS. Sort by FairId and StallId ascending. StallId is unique only within a fair.",
                "SELECT c.FairId,c.StallId,min(c.PaidOn) AS FIRST_PAID,cast(datediff('day',f.Opened,min(c.PaidOn)) AS INTEGER) AS WAIT_DAYS FROM Collection c JOIN Fair f USING(FairId) GROUP BY c.FairId,c.StallId,f.Opened ORDER BY 1,2", True)
        replace(8, "Fair receipts summary",
                "For every fair in Pune, display FairId, the number of stalls as STALLS, the number of collection receipts as RECEIPTS and the total amount received, rounded to two decimal places, as COLLECTED. Include fairs without stalls and stalls without receipts. Missing counts and totals must be zero. Count each stall once even if it has several receipts. Sort by FairId ascending.",
                "SELECT f.FairId,count(DISTINCT s.StallId) AS STALLS,count(c.CollectionId) AS RECEIPTS,round(coalesce(sum(c.Amount),0),2) AS COLLECTED FROM Fair f LEFT JOIN Stall s USING(FairId) LEFT JOIN Collection c USING(FairId,StallId) WHERE f.City='Pune' GROUP BY f.FairId ORDER BY 1", True)

    def fixture(alternate):
        # Two databases exercise ties, composite keys, multiple payments and empty venues.
        people = [["A1","Mira Sen",2022,"Passport","91230001"],["A2","Avi Roy",2024,"PAN","91230002"],["A3","Mira Sen",2024,"Passport","91230003"],["A4","Mira Sen",2024,"PAN","81230004"],["A5","Tara Das",2021,"PAN","91230005"]]
        venues = [[f"V{i+1}",place,city,cap,date] for i,(place,city,cap,date) in enumerate(zip(places,["Pune","Kochi","Pune","Pune","Surat"],[high,mid,mid-1,high+20,mid+1],["2023-04-01","2023-06-01","2024-01-01","2024-02-29","2025-03-01"]))]
        units = [["V1","U1",kinds[0],5,threshold-0.4,"A2"],["V1","U2",kinds[1],4,threshold,"A2"],["V2","U1",kinds[2],3,threshold+40,"A3"],["V3","U1",kinds[-1],2,threshold+60,"A1"],["V3","U2",kinds[0],6,threshold-1,"A3"]]
        payments = [["R3","V1","U1",150,"2024-02-29"],["R1","V2","U1",3*(threshold+40),"2023-06-01"],["R2","V1","U1",100,"2023-04-03"],["R4","V3","U1",2*(threshold+60)+10,"2024-02-01"]]
        if alternate:
            people.append(["A6","Mira Sen",2026,"Passport","81230006"])
            people.append(["A7","Avi Roy",2023,"PAN","81230007"])
            venues[4][4]="2024-03-01"
            venues[0][3]=high-1
            units[0][4]=threshold-1.01
            units.append(["V4","U4",kinds[2],4,threshold+5,"A6"])
            payments.append(["R0","V4","U4",90,"2024-03-01"])
        return [people,venues,units,payments]

    small = [
        [["B8","Dev Iyer",2025,"PAN","91000001"],["B9","Dev Iyer",2025,"Passport","81000002"]],
        [["S2",places[1],"Pune",mid,"2024-02-28"],["S1",places[0],"Kochi",high-1,"2023-05-01"]],
        [["S2","L8",kinds[0],3,threshold+0.5,"B8"],["S2","L9",kinds[-1],6,threshold-1,"B9"]],
        [["P8","S2","L8",100,"2024-03-01"]]]
    sparse = [
        [["Z1","Jia Nair",2025,"PAN","91000003"]],
        [["Z2",places[3],"Pune",mid-1,"2024-01-01"]], [], []]
    installments = fixture(False)
    installments[0].append(["A8","Tara Das",2025,"PAN","91111111"])
    installments[1][1][2]="Pune"
    installments[2].extend([["V2","U8",kinds[1],3,threshold+0.01,"A8"],
                            ["V3","U8",kinds[2],4,threshold-0.99,"A8"]])
    installments[3].extend([["R8","V2","U8",threshold,"2024-01-01"],
                            ["R9","V2","U8",threshold,"2024-03-01"]])
    fixtures=[fixture(False),small,fixture(True),sparse,installments]
    for q in questions:
        q["expected"]=[]
    for rows in fixtures:
        db=fixture_database(ddl,tables,rows)
        for q in questions:
            result=db(q["sql"])
            q["columns"]=result["columns"]
            q["expected"].append(result["rows"])
    return dict(id=key,title=title,story=story,tables=tables,structure=structure,keys=constraints,ddl=ddl,fixtures=fixtures,questions=questions)


if __name__=="__main__":
    papers=[generate(s) for s in PAPERS]
    hidden={}
    for spec,paper in zip(PAPERS,papers):
        pack = dict(fixtures=paper["fixtures"][2:], tests=[])
        hidden[paper["id"]] = pack
        paper["fixtures"]=paper["fixtures"][:2]
        fixture_ids={json.dumps(rows):i for i,rows in enumerate(pack["fixtures"])}
        for q,scenarios in zip(paper["questions"],edge_cases(spec),strict=True):
            tests=[dict(fixture=i,expected=rows) for i,rows in enumerate(q["expected"][2:])]
            for name,rows in scenarios:
                key=json.dumps(rows)
                if key not in fixture_ids:
                    fixture_ids[key]=len(pack["fixtures"])
                    pack["fixtures"].append(rows)
                db=fixture_database(paper["ddl"],paper["tables"],rows)
                expected=db(q["sql"])["rows"]
                tests.append(dict(fixture=fixture_ids[key],scenario=name,expected=expected))
            pack["tests"].append(tests)
            q["hiddenCount"]=len(tests)
            del q["sql"]
            q["expected"]=q["expected"][:2]
    for key in [*CATALOG, *TOPICS, *SAMPLES]:
        build = build_sample if key in SAMPLES else build_extra
        paper, labels = build(key, fixture_database)
        if key in TOPICS:
            paper["topic"] = True
        fixtures = paper["fixtures"]
        paper["fixtures"] = fixtures[:2]
        tests = []
        for q in paper["questions"]:
            tests.append([dict(fixture=i, scenario=label, expected=rows)
                          for i,(label,rows) in enumerate(zip(labels[2:],q["expected"][2:],strict=True))])
            q["hiddenCount"] = len(tests[-1])
            q["expected"] = q["expected"][:2]
        private = fixtures[2:]
        if key in CATALOG:
            for label,rows in two_mark_cases(CATALOG[key][-1]):
                fixture_id = len(private)
                private.append(rows)
                db = fixture_database(paper["ddl"],paper["tables"],rows)
                for i in (2,3):
                    q = paper["questions"][i]
                    tests[i].append(dict(fixture=fixture_id,scenario=label,expected=db(q["sql"])["rows"]))
                    q["hiddenCount"] = len(tests[i])
        for q in paper["questions"]:
            del q["sql"]
        hidden[key] = dict(fixtures=private,tests=tests)
        papers.append(paper)
    path=Path(__file__).resolve().parents[1]/"web/sql/sets.json"
    path.write_text(json.dumps(papers,indent=2,ensure_ascii=False),encoding="utf-8")
    (ROOT/"sql-data").mkdir(exist_ok=True)
    (ROOT/"sql-data/hidden.json").write_text(json.dumps(hidden,ensure_ascii=False),encoding="utf-8")
