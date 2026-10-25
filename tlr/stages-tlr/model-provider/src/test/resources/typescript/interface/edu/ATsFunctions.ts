import { helper } from "./util/helper";

export function greet(name: string): string {
    helper();
    return "Hello " + name;
}

export const formatName = (name: string): string => {
    return name.trim();
};

export enum Color {
    Red,
    Green,
    Blue
}
