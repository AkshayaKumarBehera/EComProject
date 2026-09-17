import fs from "node:fs/promises";
import { SpreadsheetFile, Workbook } from "@oai/artifact-tool";

const outDir = "/Users/akshayabehera/Documents/GitHub/EComProject/outputs/01a0ae95-f3e6-7530-8925-bfb1cb0f189a";
const rows = [
 ["48859480001504","Santosh Kumar","BO",3300,"KOSERA KHATOON","7008241905","48859480001504","ZERO","Z073826","Eikhar",21221,"13th-18th EMI Demand"],
 ["48858390009884","Santosh Kumar","BO",3850,"PRABHATI BISHWAL","7077494373","48858390009884","ZERO","Z039907","Raipur3",30950,"13th-18th EMI Demand"],
 ["48858390011428","Santosh Kumar","BO",4100,"NASIMA KHATUN","9124360665","48858390011428","ZERO","Z056449","Quadri Group Nua Sahi",33156,"13th-18th EMI Demand"],
 ["50028390087472","Santosh Kumar","BO",4100,"Marjina Bibi","7064209291","50028390087472","ZERO","Z033775","Quadri Group Mirzapur",22688,"13th-18th EMI Demand"],
 ["48859480000974","Santosh Kumar","BO",3310,"SASMITA JENA","8072613407","48859480000974","ZERO","Z074140","Bahadulnagar pragati 2",20901,"13th-18th EMI Demand"],
 ["48850110012740","Santosh Kumar","BO",2980,"ANNAPURNA MALLICK","8658669450","48850110012740","ZERO","Z085017","MAHAMMADPUR",23962,"13th-18th EMI Demand"],
 ["48859480010401","Santosh Kumar","BO",3290,"SHERAZUDDIN KHAN","9861610942","48859480010401","ZERO","Z079806","Quadri Group Pragati 8",24033,"13th-18th EMI Demand"],
 ["48859480010848","Santosh Kumar","BO",3290,"REHANA BIBI","8637282013","48859480010848","ZERO","Z079801","Quadri Group Pragati 9",23971,"13th-18th EMI Demand"],
 ["48858390008131","Santosh Kumar","BO",4120,"Saida Bibi","7873099278","48858390008131","ZERO","Z053111","Quadri Group Kalimohalla 6",29962,"13th-18th EMI Demand"],
 ["48850110009121","Santosh Kumar","BO",2700,"SUKANYA DAS","7816057338","48850110009121","ZERO","Z081597","SHINGODA DAS SAHI",19425,"13th-18th EMI Demand"],
 ["50020110083572","Santosh Kumar","BO",1730,"JAITUN BIBI","6372137266","50020110083572","ZERO","Z070834","Chandan bazzar bdhk",7714,"19th-24th EMI Demand"],
 ["50028390046968","Santosh Kumar","BO",3470,"Jinatun Khanam","8260372400","50028390046968","ZERO","Z029686","Quadri Group Kazi Mohalla",8405,"19th-24th EMI Demand"],
 ["50028390054810","Santosh Kumar","BO",3560,"SWARNALATA DAS","9650231674","50028390054810","ZERO","Z038163","palapur 1",9750,"19th-24th EMI Demand"],
 ["48858390009911","Santosh Kumar","BO",3860,"Pramila Jena","7657085846","48858390009911","ZERO","Z054235","BANGARPADI 2",31039,"13th-18th EMI Demand"],
 ["50020110080310","Santosh Kumar","BO",2730,"RANULATA BARIK","8847856480","50020110080310","ZERO","Z069416","Olam new",9773,"19th-24th EMI Demand"],
 ["50020340015601","Santosh Kumar","BO",3270,"MANJULATA NAYAK","9040238724","50020340015601","ZERO","Z068298","PPANCHAPADA 2",5686,"19th-24th EMI Demand"],
 ["48858390022601","Santosh Kumar","BO",4119,"Marwara Bibi","9124054417","48858390022601","ZERO","Z065112","sana shankapur 2",66600,"5th EMI Demand"],
 ["48850110019389","Santosh Kumar","BO",3005,"SATYABHAMA SUTAR","","48850110019389","ZERO","Z090214","KARANJAGUNPUR NEW 25",29290,"13th-18th EMI Demand"],
 ["500202340015590","Santosh Kumar","BO",2730,"Sanjulata Sutar","","500202340015590","ZERO","Z068298","PPANCHAPADA 2",4526,"19th-24th EMI Demand"],
 ["500283900899959","Santosh Kumar","BO",3540,"Firoja Bibi","","500283900899959","ZERO","Z031256","Quadri Group Meer Sahi",6531,"19th-24th EMI Demand"],
 ["50028390047168","Santosh Kumar","BO",3550,"Nasiba Khatun","9090030559","50028390047168","ZERO","Z031256","Quadri Group Meer Sahi",6531,"19th-24th EMI Demand"],
 ["50020110080283","Santosh Kumar","BO",2730,"SUREKHA JENA","7879127716","50020110080283","ZERO","Z069361","Jalamandua jg",9748,"19th-24th EMI Demand"],
 ["50020250010451","Santosh Kumar","BO",3560,"KANCHAN PRADHAN","9040118958","50020250010451","ZERO","Z068010","GOBINDAPUR L2",6573,"19th-24th EMI Demand"],
 ["50028390053438","Santosh Kumar","BO",3560,"Rubina Quadri","7848889261","50028390053438","ZERO","Z036563","Quadri Group Apartibindha 3",10241,"19th-24th EMI Demand"],
 ["50028390068610","Santosh Kumar","BO",3550,"KAMALA KHATUA","6290514711","50028390068610","ZERO","Z036677","raipur khatua sahi",13174,"19th-24th EMI Demand"],
 ["48858390002824","Santosh Kumar","BO",4130,"Arnapurna Bindhani","9583463967","48858390002824","ZERO","Z038130","KALIDASPUR 1",26093,"13th-18th EMI Demand"],
 ["48850110013358","Santosh Kumar","BO",2980,"CHARULATA NAIK","7873732959","48850110013358","ZERO","Z085160","Ramakrushunapur 25",23935,"13th-18th EMI Demand"],
 ["50020120117362","Santosh Kumar","BO",2594,"JYOTRIMAYEE PANDA","9438035629","50020120117362","ZERO","Z067777","Darada 24",2163,"19th-24th EMI Demand"],
 ["50020250010681","Santosh Kumar","BO",3570,"NIBITA GHADAI","8847652897","50020250010681","ZERO","Z069419","Manguli new",12996,"19th-24th EMI Demand"],
 ["50028390051738","Santosh Kumar","BO",3550,"Salma Bibi","6371336001","50028390051738","ZERO","Z027516","Sahera Bano JLG",13354,"19th-24th EMI Demand"],
 ["50020340015627","Santosh Kumar","BO",3540,"MINATI PARIDA","9583883929","50020340015627","ZERO","Z068298","PPANCHAPADA 2",6247,"19th-24th EMI Demand"],
 ["50028390084575","Santosh Kumar","BO",3550,"Tarmin Bibi","6370716764","50028390084575","ZERO","Z039145","Quadri Group Talsahi",16331,"19th-24th EMI Demand"],
 ["48858390008128","Santosh Kumar","BO",4120,"Saira Bibi","7853054958","48858390008128","ZERO","Z053111","Quadri Group Kalimohalla 6",29917,"13th-18th EMI Demand"],
 ["50028390018741","Santosh Kumar","BO",2603,"Runmaye Jena","8114822059","50028390018741","ZERO","Z027227","Saramara",2405,"19th-24th EMI Demand"],
 ["50028390052767","Santosh Kumar","BO",3560,"Farzana Khatun","7008749515","50028390052767","ZERO","Z032838","Quadri Group Nangha Mohalla",10184,"19th-24th EMI Demand"],
 ["50020110079625","Santosh Kumar","BO",2730,"KUSUM PRADHAN","7855883169","50020110079625","ZERO","Z068669","TARAGO NEW 2024",7241,"19th-24th EMI Demand"],
 ["48850110002225","Santosh Kumar","BO",2720,"MAMATA JENA","8018242650","48850110002225","ZERO","Z074773","MANJURI NEW 2025",16492,"13th-18th EMI Demand"],
 ["50020110080221","Santosh Kumar","BO",2670,"TAIYEBA KHATOON","7008534370","50020110080221","ZERO","Z069092","MOULAN MAIDAN",9884,"19th-24th EMI Demand"],
 ["50028390027852","Santosh Kumar","BO",3078,"KANAKA PATRA","8456057480","50028390027852","ZERO","Z038022","MANGULI 2",2621,"19th-24th EMI Demand"],
 ["50028390084690","Santosh Kumar","BO",3550,"Farzana Quadri","8337902639","50028390084690","ZERO","Z047147","Quadri Group Apartibindha 4",16483,"19th-24th EMI Demand"],
 ["50028390054823","Santosh Kumar","BO",3560,"MANJULATA DAS","9599033757","50028390054823","ZERO","Z038163","palapur 1",9880,"19th-24th EMI Demand"]
];

const headers = ["ACCOUNT_NUMBER","RMName","BUCK","CURRENT_EMI","CUSTOMER_NAME","CUSTOMER_CONTACT","ACCOUNT_NUMBER_COPY","Remarks","GroupID","GroupName","POS","EMI Demand"];
const wb = Workbook.create();
const sh = wb.worksheets.add("Accounts");
sh.showGridLines = false;
sh.getRange("A1:L1").merge();
sh.getRange("A1").values = [["Account and EMI demand data"]];
sh.getRange("A2:L2").merge();
sh.getRange("A2").values = [["Source: page1.jpeg. Three customer contact values were left blank because the paper fold obscures them."]];
sh.getRange("A4:L4").values = [headers];
sh.getRange("A5:A45").format.numberFormat = "@";
sh.getRange("F5:G45").format.numberFormat = "@";
sh.getRange("A5").write(rows);
const last = rows.length + 4;
const all = sh.getRange(`A1:L${last}`);
all.format.font = {name:"Arial", size:10, color:"#1F2937"};
all.format.verticalAlignment = "center";
sh.getRange("A1:L1").format = {font:{name:"Arial",size:15,bold:true,color:"#17365D"},rowHeight:26};
sh.getRange("A2:L2").format = {font:{name:"Arial",size:9,italic:true,color:"#6B7280"},rowHeight:20};
sh.getRange("A4:L4").format = {fill:"#1F4E78",font:{name:"Arial",size:10,bold:true,color:"#FFFFFF"},horizontalAlignment:"center",verticalAlignment:"center",wrapText:true,rowHeight:32,borders:{preset:"inside",style:"thin",color:"#FFFFFF"}};
sh.getRange(`A5:L${last}`).format.borders = {insideHorizontal:{style:"thin",color:"#D9E2F3"},bottom:{style:"thin",color:"#A6B8CC"}};
sh.getRange(`D5:D${last}`).format.numberFormat = "#,##0";
sh.getRange(`K5:K${last}`).format.numberFormat = "#,##0";
sh.getRange(`A5:A${last}`).format.numberFormat = "@";
sh.getRange(`F5:G${last}`).format.numberFormat = "@";
sh.getRange(`A5:C${last}`).format.horizontalAlignment = "left";
sh.getRange(`F5:I${last}`).format.horizontalAlignment = "left";
sh.getRange(`D5:D${last}`).format.horizontalAlignment = "right";
sh.getRange(`K5:K${last}`).format.horizontalAlignment = "right";
sh.getRange(`F5:F${last}`).conditionalFormats.add("containsBlanks", {format:{fill:"#FFF2CC",font:{color:"#9C6500",bold:true}}});
sh.getRange("A:A").format.columnWidth = 19;
sh.getRange("B:B").format.columnWidth = 17;
sh.getRange("C:C").format.columnWidth = 8;
sh.getRange("D:D").format.columnWidth = 13;
sh.getRange("E:E").format.columnWidth = 24;
sh.getRange("F:F").format.columnWidth = 18;
sh.getRange("G:G").format.columnWidth = 21;
sh.getRange("H:H").format.columnWidth = 11;
sh.getRange("I:I").format.columnWidth = 12;
sh.getRange("J:J").format.columnWidth = 30;
sh.getRange("K:K").format.columnWidth = 12;
sh.getRange("L:L").format.columnWidth = 23;
sh.freezePanes.freezeRows(4);
const table = sh.tables.add(`A4:L${last}`, true, "AccountsTable");
table.style = "TableStyleMedium2";
table.showFilterButton = true;
sh.tabColor = "#1F4E78";

wb.recalculate();
const check = await wb.inspect({kind:"table",range:`Accounts!A1:L${last}`,include:"values,formulas",tableMaxRows:50,tableMaxCols:12,maxChars:16000});
console.log(check.ndjson);
const errors = await wb.inspect({kind:"match",searchTerm:"#REF!|#DIV/0!|#VALUE!|#NAME\\?|#N/A|#NUM!|#NULL!|#SPILL!|#CALC!",options:{useRegex:true,maxResults:100},summary:"final formula error scan"});
console.log(errors.ndjson);
const preview = await wb.render({sheetName:"Accounts",range:`A1:L${last}`,scale:1,format:"png"});
await fs.mkdir(outDir,{recursive:true});
await fs.writeFile(`${outDir}/accounts_preview.png`,new Uint8Array(await preview.arrayBuffer()));
const output = await SpreadsheetFile.exportXlsx(wb);
await output.save(`${outDir}/page1_accounts.xlsx`);
