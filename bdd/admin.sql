drop database if exists  adminSys;  
create database adminSys;
use adminSys;

create table login(
    id int primary key auto_increment,
    mail varchar(50),
    mdp varchar(50)
);

insert into login(mail, mdp) values ('admin', 'admin');

create table employee(
    id int primary key auto_increment,
    nom varchar(40),
    prenom varchar(50),
    ip varchar(30)
);

create table historiqueListApplicationEmployee(
    id int primary key auto_increment,
    idEmployee int,
    nomApplication varchar(30),
    commencement datetime,
    fin datetime,
    duree datetime,
    foreign key (idEmployee) references employee(id)
);

create table message(
    id int primary key auto_increment,
    idEmployee int,
    message text,
    date datetime,
    isAdmin boolean,
    foreign key (idEmployee) references employee(id)
);

