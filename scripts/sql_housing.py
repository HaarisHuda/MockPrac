"""Har-Ghar Portal fixtures in Allottee, Project, Unit, Payment order."""
from copy import deepcopy

SCHEMA = {
    "Allottee": [
        ("AllotteeId","VARCHAR(10) PRIMARY KEY","Registration identifier"),
        ("AllotteeName","VARCHAR(80) NOT NULL","Full name, possibly shared"),
        ("RegistrationYear","INTEGER NOT NULL","Year of registration"),
        ("IdProof","VARCHAR(30) NOT NULL","Identity document type"),
        ("ContactNo","VARCHAR(10) NOT NULL","Contact number")],
    "Project": [
        ("ProjectId","VARCHAR(10) PRIMARY KEY","Housing project identifier"),
        ("ProjectName","VARCHAR(100) NOT NULL","Scheme name"),
        ("Location","VARCHAR(50) NOT NULL","City"),
        ("TotalUnits","INTEGER NOT NULL","Planned housing capacity"),
        ("LaunchDate","DATE NOT NULL","Project launch date")],
    "Unit": [
        ("ProjectId","VARCHAR(10) REFERENCES Project(ProjectId)","Parent project"),
        ("UnitId","VARCHAR(10)","Unit number within a project"),
        ("UnitType","VARCHAR(10) NOT NULL","Studio, 1BHK, 2BHK or 3BHK"),
        ("AreaSqft","INTEGER NOT NULL","Area in square feet"),
        ("PricePerSqft","DECIMAL(12,2) NOT NULL","Rate per square foot"),
        ("AllotteeId","VARCHAR(10) REFERENCES Allottee(AllotteeId)","Registered allottee")],
    "Payment": [
        ("PaymentId","VARCHAR(10) PRIMARY KEY","Receipt identifier"),
        ("ProjectId","VARCHAR(10) NOT NULL","Project of the paid unit"),
        ("UnitId","VARCHAR(10) NOT NULL","Unit receiving payment"),
        ("Installment","DECIMAL(15,2) NOT NULL","Amount received"),
        ("PaymentDate","DATE NOT NULL","Receipt date")]
}
KEYS = {"Unit":["PRIMARY KEY (ProjectId,UnitId)"],
        "Payment":["FOREIGN KEY (ProjectId,UnitId) REFERENCES Unit(ProjectId,UnitId)"]}

def cases():
    base = [
        [["A001","Rajesh Kumar",2021,"Passport","9876543210"],
         ["A002","Sunita Devi",2022,"PAN Card","8123456789"],
         ["A003","Mohit Sharma",2022,"Voter ID","9988776659"],
         ["A004","Kavita Devi",2023,"Passport","9090909090"],
         ["A005","Rajesh Kumar",2023,"Passport","8088888888"],
         ["A006","Anita Jain",2023,"Passport","9777777779"]],
        [["P001","Haryana Awas Yojana Phase-I","Gurgaon",500,"2024-04-15"],
         ["P002","Pradhan Mantri Awas Yojana","Panipat",300,"2024-06-10"],
         ["P003","Affordable Housing Scheme","Gurgaon",400,"2024-08-25"],
         ["P004","EWS Housing Project","Panipat",250,"2025-02-20"],
         ["P005","Smart City Housing","Panipat",350,"2025-03-12"],
         ["P006","Project P006","Panipat",200,"2025-04-01"]],
        [["P001","U001","1BHK",450,3500.5,"A001"],
         ["P001","U002","2BHK",650,3200,"A002"],
         ["P003","U001","1BHK",500,2800.7,"A003"],
         ["P003","U002","3BHK",850,2500,"A004"],
         ["P004","U001","Studio",350,4000,"A004"],
         ["P005","U001","2BHK",720,3100.2,"A002"],
         ["P006","U001","1BHK",480,2200.5,"A003"],
         ["P006","U002","1BHK",480,2200.5,"A005"]],
        [["PAY001","P001","U001",157522.5,"2025-08-10"],
         ["PAY002","P004","U001",1400000,"2025-08-11"],
         ["PAY003","P006","U001",140000,"2025-09-12"],
         ["PAY004","P005","U001",212500,"2025-09-13"],
         ["PAY005","P001","U002",208000,"2025-10-14"],
         ["PAY006","P003","U001",223344,"2025-10-15"],
         ["PAY007","P001","U001",105600,"2025-10-16"],
         ["PAY008","P006","U001",140350,"2025-10-17"],
         ["PAY009","P006","U001",157522.5,"2025-10-17"]]]
    tests = [("Original paper with reconstructed P006",base)]
    def variant(label):
        rows = deepcopy(base)
        tests.append((label,rows))
        return rows

    a,p,u,b = variant("Vacant project and tied launch years")
    p[1][2] = "Gurgaon"
    p[-1][3] = 299
    u[0][4] = 2999.01
    a[1][1:4] = ["Rajesh Kumar",2023,"Passport"]
    b.clear()
    variant("Same name but different proof")[0][4][3] = "PAN Card"
    variant("Three matching registrations")[0][5][1] = "Rajesh Kumar"
    variant("Latest year has no allotments")[0][-1][2] = 2024
    variant("Latest phone starts with eight")[0][3][4] = "8999999999"
    variant("Two units for one person in one project")[2][2][5] = "A004"
    variant("Project without units")[1][1][2] = "Gurgaon"
    variant("Tied launch years at cutoff")[1][-1][3] = 250
    variant("Payment on launch day")[3][0][-1] = "2024-04-15"
    variant("Leap day in interval")[1][0][-1] = "2024-02-28"
    variant("Overpayment")[3][1][3] = 1400001
    variant("One paisa outstanding")[3][1][3] = 1399999.99
    variant("Repeated equal installments")[3][6][3] = 157522.5
    variant("No payments")[3].clear()
    variant("No units or payments")[2:] = [[],[]]
    for label,table,col,value in [
            ("No qualifying projects",1,3,249),("Below high occupancy",1,3,499),
            ("No Gurgaon projects",1,2,"Panipat"),("Only studios",2,2,"Studio")]:
        for row in variant(label)[table]:
            row[col] = value
    for row,price in zip(variant("Ceiling boundaries")[2],[2999,2999.01,2999.49,3000]):
        row[4] = price
    for table in variant("Reverse insertion order"):
        table.reverse()
    return tests
